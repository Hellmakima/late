import asyncio
import logging
from collections.abc import Callable
from typing import Any

logger = logging.getLogger(__name__)


class TaskScheduler:
    def __init__(self, delay: float = 300):
        self.delay = delay
        self.last_run: dict[str, float] = {}
        self.scheduled: dict[str, asyncio.Task[None]] = {}
        self.running: set[str] = set()
        self.lock = asyncio.Lock()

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
                task = asyncio.create_task(
                    self._delayed_run(name, func)
                )
                self.scheduled[name] = task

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

        try:
            await asyncio.sleep(self.delay)

            async with self.lock:
                if self.scheduled.get(name) is not current:
                    return

                self.scheduled.pop(name, None)

                if name in self.running:
                    return

                loop = asyncio.get_running_loop()
                self._start_locked(name, func, loop.time())

        except asyncio.CancelledError:
            raise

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

scheduler = TaskScheduler(delay=300)

'''
# Usage

from task_scheduler import scheduler

async def trigger():
    await scheduler.trigger("file_writer", write_to_file)
    return {"status": "triggered"}
'''