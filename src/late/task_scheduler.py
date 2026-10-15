import asyncio
import logging
from collections.abc import Callable
from typing import Any

logger = logging.getLogger(__name__)


class TaskScheduler:
    def __init__(self, delay: float = 60):
        self.delay = delay
        self.last_run: dict[str, float] = {}
        self.scheduled: dict[str, asyncio.Task[None]] = {}
        self.running: set[str] = set()
        self.lock = asyncio.Lock()
        self.pending_funcs: dict[str, Callable[[], Any]] = {}

    async def trigger(
        self,
        name: str,
        func: Callable[[], Any],
    ) -> None:
        loop = asyncio.get_running_loop()

        async with self.lock:
            # Already scheduled or currently running
            if name in self.scheduled or name in self.running:
                return

            last = self.last_run.get(name)

            # Never run before, or cooldown has elapsed.
            if last is None or loop.time() - last >= self.delay:
                self._start_locked(name, func, loop.time())
            else:
                # Schedule for 5 minutes after this trigger.
                task = asyncio.create_task(self._delayed_run(name, func))
                self.scheduled[name] = task
                self.pending_funcs[name] = func

    def _start_locked(
        self,
        name: str,
        func: Callable[[], Any],
        now: float,
    ) -> None:
        self.running.add(name)
        self.last_run[name] = now
        asyncio.create_task(self._execute(name, func))

    async def _delayed_run(
        self,
        name: str,
        func: Callable[[], Any],
    ) -> None:
        current = asyncio.current_task()

        await asyncio.sleep(self.delay)

        async with self.lock:
            if self.scheduled.get(name) is not current:
                return

            self.scheduled.pop(name, None)
            self.pending_funcs.pop(name, None)

            if name in self.running:
                return

            loop = asyncio.get_running_loop()
            self._start_locked(name, func, loop.time())

    async def _execute(
        self,
        name: str,
        func: Callable[[], Any],
    ) -> None:
        try:
            await asyncio.to_thread(func)
        except Exception:
            logger.exception("Task %s failed", name)
        finally:
            async with self.lock:
                self.running.discard(name)

    async def flush(self) -> None:
        loop = asyncio.get_running_loop()

        async with self.lock:
            pending = list(self.pending_funcs.items())

            for name, func in pending:
                task = self.scheduled.pop(name, None)
                self.pending_funcs.pop(name, None)

                if task is not None:
                    task.cancel()

                if name not in self.running:
                    self._start_locked(name, func, loop.time())


scheduler = TaskScheduler(delay=60)
"""
### schedule tasks
Usage
```py
from task_scheduler import scheduler
from functools import partial

async def trigger():
    await scheduler.trigger("file_writer", partial(write_to_file, tasks))
    return {"status": "triggered"}
```
"""

"""
# Caveat
Not exactly. Your `asyncio.Lock()` prevents `trigger()` and `flush()` from modifying the scheduler's state at the same time.

The important distinction is between a task being scheduled, starting, and already running.

### What happens in each scenario?

1. `trigger()` runs first

- If the cooldown has elapsed, `trigger()` marks the task as running and schedules `_execute()`.
- If the cooldown hasn't elapsed, `trigger()` adds the task to `scheduled` and `pending_funcs`.
- If `flush()` runs afterward, it starts the pending tasks immediately. Tasks already running are left alone.

2. `flush()` runs first

- It removes pending tasks from `scheduled` and `pending_funcs`.
- It cancels their delayed timers.
- It marks each task as running and schedules `_execute()`.
- If `trigger()` runs afterward with the same name, it sees that name in `running` and ignores the trigger.

### Can the same task execute twice?

Under normal operation, no. Your lock and `running` set prevent that.

There is one subtle point: `_start_locked()` uses `asyncio.create_task()` to schedule `_execute()`. The execution coroutine may not have started yet, but the name is already in `running`, so another `trigger()` or `flush()` won't start a duplicate.

The relevant state transitions are:

Pending — in `scheduled` and `pending_funcs`

Timer expires or `flush()` is called

Running — name added to `running`

Execution finishes

Idle — name removed from `running`

One caveat: `flush()` doesn't wait for tasks to finish. It only initiates their execution. If you want `flush()` to wait until all pending tasks have completed, you'd need to track the execution tasks and await them.
"""
