from contextlib import asynccontextmanager

from fastapi import FastAPI

from scheduler import scheduler, sync_tasks


@asynccontextmanager
async def lifespan(app: FastAPI):
    scheduler.add_job(sync_tasks, "interval", hours=1, id="sync_tasks")
    scheduler.start()
    yield
    scheduler.shutdown()

app = FastAPI(lifespan=lifespan)

@app.post("/sync")
def trigger_sync():
    sync_tasks()
    return {"ok": True}