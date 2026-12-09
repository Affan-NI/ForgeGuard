"""Prediction microservice (Prediction Layer of the architecture).

Run:   uvicorn service.app:app --host 0.0.0.0 --port 8000      (from the ml/ directory)
Docs:  http://localhost:8000/docs
"""
from __future__ import annotations

import logging
import os
import sys
import time
import warnings
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Literal

import joblib
import pandas as pd
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, ConfigDict, Field

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))                       # makes `pdm_ml` importable (needed to unpickle)
from pdm_ml import features as F                    # noqa: E402
from pdm_ml.training import or_of_modes             # noqa: E402

warnings.filterwarnings("ignore", category=FutureWarning)
log = logging.getLogger("pdm.service")
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")

BUNDLE_PATH = Path(os.getenv("PDM_BUNDLE", ROOT / "models" / "pdm_bundle.joblib"))
MODE_THRESHOLD = 0.5
STATE: dict = {}


@asynccontextmanager
async def lifespan(_: FastAPI):
    if not BUNDLE_PATH.exists():
        raise RuntimeError(f"Model bundle not found at {BUNDLE_PATH}. Run `python train.py` first.")
    STATE["bundle"] = joblib.load(BUNDLE_PATH)
    b = STATE["bundle"]
    log.info("Loaded model bundle v%s (%s, threshold=%.2f)", b["version"], b["binary_model_name"], b["threshold"])
    yield
    STATE.clear()


app = FastAPI(title="Predictive Maintenance ML Service", version="1.0.0", lifespan=lifespan)


# ----------------------------------------------------------------------------- schemas
class SensorInput(BaseModel):
    type: Literal["L", "M", "H"] = Field(..., description="Product quality variant")
    air_temperature: float = Field(..., ge=250, le=350, description="Kelvin")
    process_temperature: float = Field(..., ge=250, le=400, description="Kelvin")
    rotational_speed: float = Field(..., gt=0, le=10000, description="rpm")
    torque: float = Field(..., ge=0, le=500, description="Nm")
    tool_wear: float = Field(..., ge=0, le=2000, description="minutes")


class Prediction(BaseModel):
    model_config = ConfigDict(protected_namespaces=())

    failure_probability: float
    failure_predicted: bool
    threshold: float
    failure_modes: dict[str, float]
    tool_change_advised: bool = Field(False, description="tool wear is inside the 200-240 min replacement window")
    predicted_mode: str | None = Field(None, description="TWF/HDF/PWF/OSF, UNSPECIFIED or null")
    predicted_mode_name: str | None = None
    model_name: str
    model_version: str
    inference_ms: float


# ---------------------------------------------------------------------------- helpers
def _frame(items: list[SensorInput]) -> pd.DataFrame:
    return pd.DataFrame({
        "type": [i.type for i in items],
        "air_temp": [i.air_temperature for i in items],
        "process_temp": [i.process_temperature for i in items],
        "rpm": [i.rotational_speed for i in items],
        "torque": [i.torque for i in items],
        "tool_wear": [i.tool_wear for i in items],
    })[F.RAW_FEATURES]


def _predict(items: list[SensorInput]) -> list[Prediction]:
    t0 = time.perf_counter()
    b = STATE["bundle"]
    X = _frame(items)
    mode_p = {m: mdl.predict_proba(X)[:, 1] for m, mdl in b["mode_models"].items()}
    if b.get("binary_strategy") == "mode_ensemble":
        p = or_of_modes(mode_p)
    else:
        p = b["binary_model"].predict_proba(X)[:, 1]
    per_item_ms = (time.perf_counter() - t0) * 1000.0 / len(items)

    out = []
    for i in range(len(items)):
        modes = {m: round(float(mode_p[m][i]), 4) for m in mode_p}
        flagged = float(p[i]) >= b["threshold"]
        top = max(modes, key=modes.get)
        if modes[top] >= MODE_THRESHOLD:
            predicted = top
        elif flagged:
            predicted = "UNSPECIFIED"
        else:
            predicted = None
        out.append(Prediction(
            failure_probability=round(float(p[i]), 4), failure_predicted=flagged,
            threshold=b["threshold"], failure_modes=modes, predicted_mode=predicted,
            tool_change_advised=bool(items[i].tool_wear >= 200),
            predicted_mode_name=F.MODE_NAMES.get(predicted) if predicted and predicted != "UNSPECIFIED"
            else ("Unspecified (possible tool wear / random)" if predicted else None),
            model_name=b["binary_model_name"], model_version=b["version"],
            inference_ms=round(per_item_ms, 3)))
    return out


# ------------------------------------------------------------------------------ routes
@app.get("/health")
def health():
    b = STATE.get("bundle")
    return {"status": "ok" if b else "loading", "model_version": b and b["version"]}


@app.get("/model-info")
def model_info():
    b = STATE["bundle"]
    return {"model_name": b["binary_model_name"], "strategy": b.get("binary_strategy", "single_model"),
            "version": b["version"], "trained_at": b["trained_at"],
            "threshold": b["threshold"], "feature_set": b["feature_set"],
            "failure_modes": list(b["mode_models"].keys())}


@app.post("/predict", response_model=Prediction)
def predict(reading: SensorInput):
    return _predict([reading])[0]


@app.post("/predict/batch", response_model=list[Prediction])
def predict_batch(readings: list[SensorInput]):
    if not readings:
        raise HTTPException(status_code=422, detail="Empty batch")
    if len(readings) > 1000:
        raise HTTPException(status_code=413, detail="Batch limited to 1000 readings")
    return _predict(readings)
