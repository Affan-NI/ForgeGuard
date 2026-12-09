"""Training / evaluation utilities for the predictive-maintenance models.

Protocol (identical to the original notebook so results stay comparable):
    * 80 % development set / 20 % hold-out TEST set  (stratified, seed 42)
    * development set -> 80 % train / 20 % validation (stratified, seed 42)
Model selection and threshold tuning use only the development data (5-fold CV);
the test set is touched exactly once, at the very end.
"""
from __future__ import annotations

import datetime as dt
import json
import warnings
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from imblearn.over_sampling import SMOTENC
from imblearn.pipeline import Pipeline as ImbPipeline
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import GradientBoostingClassifier, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score, average_precision_score, balanced_accuracy_score, confusion_matrix,
    f1_score, fbeta_score, matthews_corrcoef, precision_score, recall_score, roc_auc_score,
)
from sklearn.model_selection import StratifiedKFold, cross_val_predict, train_test_split
from sklearn.preprocessing import FunctionTransformer, OneHotEncoder, StandardScaler
from sklearn.svm import SVC

from . import features as F

warnings.filterwarnings("ignore", category=FutureWarning)   # sklearn>=1.9 deprecates SVC(probability=True)

SEED = 42
MODEL_NAMES = ["Logistic Regression", "Random Forest", "Gradient Boosting", "SVM"]


# --------------------------------------------------------------------------- data
def load_data(path: str | Path) -> pd.DataFrame:
    df = pd.read_csv(path, encoding="utf-8-sig")
    out = df.rename(columns=F.CSV_RENAME)
    keep = F.RAW_FEATURES + ["failure"] + F.ALL_MODES
    return out[keep].copy()


def split_data(df: pd.DataFrame) -> dict:
    X, y = df[F.RAW_FEATURES], df["failure"]
    M = df[F.ALL_MODES]
    X_dev, X_test, y_dev, y_test, M_dev, M_test = train_test_split(
        X, y, M, test_size=0.20, random_state=SEED, stratify=y)
    X_tr, X_val, y_tr, y_val = train_test_split(
        X_dev, y_dev, test_size=0.20, random_state=SEED, stratify=y_dev)
    return dict(X_dev=X_dev, y_dev=y_dev, M_dev=M_dev, X_test=X_test, y_test=y_test,
                M_test=M_test, X_tr=X_tr, y_tr=y_tr, X_val=X_val, y_val=y_val)


# ------------------------------------------------------------------ pipelines
def _model(name: str, class_weight=None):
    if name == "Logistic Regression":
        return LogisticRegression(max_iter=2000, random_state=SEED, class_weight=class_weight)
    if name == "Random Forest":
        return RandomForestClassifier(n_estimators=300, random_state=SEED, n_jobs=-1,
                                      class_weight=class_weight)
    if name == "Gradient Boosting":
        return GradientBoostingClassifier(n_estimators=200, learning_rate=0.05, max_depth=3,
                                          random_state=SEED)
    if name == "SVM":
        return SVC(kernel="rbf", C=1.0, gamma="scale", probability=True, random_state=SEED,
                   class_weight=class_weight)
    raise ValueError(name)


def _prep(numeric_cols):
    return ColumnTransformer([
        ("num", StandardScaler(), numeric_cols),
        ("cat", OneHotEncoder(handle_unknown="ignore", sparse_output=False), F.CATEGORICAL),
    ])


def build_pipeline(model_name: str, feature_set: str = "engineered", smote: bool = True):
    """feature_set: 'raw' (original notebook) or 'engineered' (domain features)."""
    if feature_set == "engineered":
        fe, cols = FunctionTransformer(F.add_features), F.NUMERIC_ENGINEERED
    else:
        fe, cols = FunctionTransformer(F.passthrough_raw), F.NUMERIC_RAW
    steps = []
    if smote:   # type is column 0 of RAW_FEATURES
        steps.append(("smote", SMOTENC(categorical_features=[0], random_state=SEED)))
    steps += [("fe", fe), ("prep", _prep(cols)),
              ("clf", _model(model_name, None if smote else "balanced"))]
    return ImbPipeline(steps)


def build_mode_pipeline():
    """One binary classifier per failure mode (multi-label formulation)."""
    return ImbPipeline([
        ("fe", FunctionTransformer(F.add_features)),
        ("prep", _prep(F.NUMERIC_ENGINEERED)),
        ("clf", RandomForestClassifier(n_estimators=300, random_state=SEED, n_jobs=-1,
                                       class_weight="balanced_subsample", min_samples_leaf=2)),
    ])


# ------------------------------------------------------------------- metrics
def best_threshold(y_true, prob, beta: float = 2.0) -> tuple[float, float]:
    """Threshold maximising F-beta (beta=2 -> recall counts 4x as much as precision,
    because a missed failure is far costlier than a false alarm). Returns (thr, score).
    Ties (plateaus) resolve to the middle of the plateau for robustness."""
    grid = np.round(np.arange(0.05, 0.951, 0.01), 2)
    scores = np.array([fbeta_score(y_true, (prob >= t).astype(int), beta=beta, zero_division=0)
                       for t in grid])
    best = scores.max()
    winners = grid[scores >= best - 1e-12]
    return float(np.median(winners)), float(best)


ENSEMBLE_NAME = "Failure-mode ensemble"


def or_of_modes(mode_probs: dict) -> np.ndarray:
    """P(machine failure) = 1 - prod(1 - P(mode))  ("failure if ANY predictable mode occurs")."""
    return 1.0 - np.prod([1.0 - np.asarray(p) for p in mode_probs.values()], axis=0)


def classification_report_dict(y_true, prob, threshold: float) -> dict:
    pred = (np.asarray(prob) >= threshold).astype(int)
    tn, fp, fn, tp = confusion_matrix(y_true, pred, labels=[0, 1]).ravel()
    return {
        "threshold": float(threshold),
        "accuracy": accuracy_score(y_true, pred),
        "precision": precision_score(y_true, pred, zero_division=0),
        "recall": recall_score(y_true, pred, zero_division=0),
        "f1": f1_score(y_true, pred, zero_division=0),
        "f2": fbeta_score(y_true, pred, beta=2, zero_division=0),
        "specificity": tn / (tn + fp) if (tn + fp) else float("nan"),
        "balanced_accuracy": balanced_accuracy_score(y_true, pred),
        "mcc": matthews_corrcoef(y_true, pred),
        "roc_auc": roc_auc_score(y_true, prob),
        "pr_auc": average_precision_score(y_true, prob),
        "confusion_matrix": [[int(tn), int(fp)], [int(fn), int(tp)]],
    }


# -------------------------------------------------------------- experiments
def reproduce_baseline(split: dict) -> pd.DataFrame:
    """Original notebook protocol: raw features + SMOTENC, fit on train, score on validation."""
    rows = []
    for name in MODEL_NAMES:
        pipe = build_pipeline(name, "raw", smote=True).fit(split["X_tr"], split["y_tr"])
        prob = pipe.predict_proba(split["X_val"])[:, 1]
        r = classification_report_dict(split["y_val"], prob, 0.5)
        rows.append({"Model": name, **{k: r[k] for k in
                     ["accuracy", "precision", "recall", "f1", "roc_auc", "pr_auc"]}})
    return pd.DataFrame(rows).round(4)


def cross_validated_comparison(split: dict, n_splits: int = 5):
    """5-fold CV on the development set for every (feature set x model).
    Returns (summary DataFrame, dict of out-of-fold probabilities)."""
    skf = StratifiedKFold(n_splits=n_splits, shuffle=True, random_state=SEED)
    X, y = split["X_dev"], split["y_dev"]
    rows, oof = [], {}
    for fs in ["raw", "engineered"]:
        for name in MODEL_NAMES:
            pipe = build_pipeline(name, fs, smote=True)
            prob = cross_val_predict(pipe, X, y, cv=skf, method="predict_proba", n_jobs=-1)[:, 1]
            thr, _ = best_threshold(y, prob)
            r = classification_report_dict(y, prob, thr)
            oof[(fs, name)] = prob
            rows.append({"Features": fs, "Model": name, "PR-AUC": r["pr_auc"],
                         "ROC-AUC": r["roc_auc"], "Tuned thr.": thr,
                         "Precision": r["precision"], "Recall": r["recall"],
                         "F1": r["f1"], "F2": r["f2"]})
    # candidate 9: one RF per failure mode, combined with a probabilistic OR (engineered features)
    mode_oof = {m: cross_val_predict(build_mode_pipeline(), X, split["M_dev"][m], cv=skf,
                                     method="predict_proba", n_jobs=-1)[:, 1] for m in F.MODES}
    prob = or_of_modes(mode_oof)
    thr, _ = best_threshold(y, prob)
    r = classification_report_dict(y, prob, thr)
    oof[("engineered", ENSEMBLE_NAME)] = prob
    rows.append({"Features": "engineered", "Model": ENSEMBLE_NAME, "PR-AUC": r["pr_auc"],
                 "ROC-AUC": r["roc_auc"], "Tuned thr.": thr, "Precision": r["precision"],
                 "Recall": r["recall"], "F1": r["f1"], "F2": r["f2"]})
    return pd.DataFrame(rows).round(4), oof


def evaluate_modes(split: dict, mode_models: dict) -> pd.DataFrame:
    rows = []
    for m, pipe in mode_models.items():
        y_true = split["M_test"][m].values
        prob = pipe.predict_proba(split["X_test"])[:, 1]
        pred = (prob >= 0.5).astype(int)
        rows.append({"Mode": m, "Name": F.MODE_NAMES[m], "Test positives": int(y_true.sum()),
                     "Precision": precision_score(y_true, pred, zero_division=0),
                     "Recall": recall_score(y_true, pred, zero_division=0),
                     "F1": f1_score(y_true, pred, zero_division=0),
                     "PR-AUC": average_precision_score(y_true, prob) if y_true.sum() else np.nan})
    return pd.DataFrame(rows).round(4)


# ------------------------------------------------------------------- driver
def train_and_save(data_path, out_dir, n_splits: int = 5, verbose: bool = True) -> dict:
    out_dir = Path(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    log = print if verbose else (lambda *a, **k: None)

    df = load_data(data_path)
    sp = split_data(df)
    log(f"dev={len(sp['X_dev'])} test={len(sp['X_test'])} "
        f"(failures: dev={int(sp['y_dev'].sum())}, test={int(sp['y_test'].sum())})")

    log("\n[1/4] Reproducing original-notebook baseline (raw features, validation split)")
    baseline = reproduce_baseline(sp)
    log(baseline.to_string(index=False))

    log("\n[2/4] 5-fold CV on development set: raw vs engineered features")
    cv, oof = cross_validated_comparison(sp, n_splits)
    log(cv.to_string(index=False))

    best_row = cv[cv.Features == "engineered"].sort_values(["PR-AUC", "F2"], ascending=False).iloc[0]
    best_name = best_row["Model"]
    prob_oof = oof[("engineered", best_name)]
    threshold, _ = best_threshold(sp["y_dev"], prob_oof)
    log(f"\nSelected model: {best_name} | threshold (max-F2 on out-of-fold) = {threshold:.2f}")

    log("\n[3/4] Fitting final models on the full development set; scoring held-out TEST set once")
    mode_models = {m: build_mode_pipeline().fit(sp["X_dev"], sp["M_dev"][m]) for m in F.MODES}
    if best_name == ENSEMBLE_NAME:
        strategy, final = "mode_ensemble", None
        p_test = or_of_modes({m: mdl.predict_proba(sp["X_test"])[:, 1] for m, mdl in mode_models.items()})
    else:
        strategy = "single_model"
        final = build_pipeline(best_name, "engineered", smote=True).fit(sp["X_dev"], sp["y_dev"])
        p_test = final.predict_proba(sp["X_test"])[:, 1]
    test_metrics = classification_report_dict(sp["y_test"], p_test, threshold)
    log(json.dumps({k: (round(v, 4) if isinstance(v, float) else v)
                    for k, v in test_metrics.items()}))

    # raw-feature GB baseline on the same test set (what the original notebook would give)
    raw_best = build_pipeline("Gradient Boosting", "raw", smote=True).fit(sp["X_dev"], sp["y_dev"])
    p_raw = raw_best.predict_proba(sp["X_test"])[:, 1]
    raw_thr, _ = best_threshold(sp["y_dev"], oof[("raw", "Gradient Boosting")])
    raw_test = classification_report_dict(sp["y_test"], p_raw, raw_thr)

    log("\n[4/4] Failure-mode classifiers (one binary model per mode)")
    modes_df = evaluate_modes(sp, mode_models)
    log(modes_df.to_string(index=False))

    version = dt.datetime.now(dt.timezone.utc).strftime("%Y.%m.%d-%H%M")
    bundle = {
        "version": version,
        "trained_at": dt.datetime.now(dt.timezone.utc).isoformat(),
        "binary_model_name": best_name,
        "binary_strategy": strategy,          # "single_model" | "mode_ensemble"
        "binary_model": final,                # None when strategy == "mode_ensemble"
        "threshold": threshold,
        "mode_models": mode_models,
        "feature_set": "engineered",
        "raw_features": F.RAW_FEATURES,
    }
    joblib.dump(bundle, out_dir / "pdm_bundle.joblib", compress=3)

    metrics = {
        "version": version,
        "selected_model": best_name,
        "binary_strategy": strategy,
        "threshold": threshold,
        "threshold_policy": "maximise F2 on 5-fold out-of-fold predictions of the development set",
        "test": test_metrics,
        "test_raw_feature_baseline": raw_test,
        "cv_comparison": cv.to_dict(orient="records"),
        "notebook_baseline_validation": baseline.to_dict(orient="records"),
        "failure_modes_test": modes_df.to_dict(orient="records"),
        "dataset": {"rows": int(len(df)), "failures": int(df.failure.sum()),
                    "test_rows": int(len(sp["X_test"])), "test_failures": int(sp["y_test"].sum())},
    }
    (out_dir / "metrics.json").write_text(json.dumps(metrics, indent=2, default=float))
    log(f"\nSaved {out_dir/'pdm_bundle.joblib'} and metrics.json")
    return {"bundle": bundle, "metrics": metrics, "split": sp, "oof": oof, "cv": cv,
            "p_test": p_test, "p_test_raw": p_raw, "modes_df": modes_df, "baseline": baseline}
