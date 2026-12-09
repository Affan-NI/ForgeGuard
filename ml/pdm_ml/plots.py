"""Matplotlib figures used by the notebook and the project report."""
from __future__ import annotations

from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import seaborn as sns
from sklearn.metrics import average_precision_score, precision_recall_curve, roc_auc_score, roc_curve

from . import features as F

plt.rcParams.update({"figure.dpi": 130, "axes.grid": True, "grid.alpha": .25, "axes.spines.top": False,
                     "axes.spines.right": False})


def _save(fig, path):
    if path:
        Path(path).parent.mkdir(parents=True, exist_ok=True)
        fig.savefig(path, bbox_inches="tight")
    return fig


def model_comparison(cv_df, path=None):
    d = cv_df.copy()
    d["label"] = d["Model"].str.replace("Failure-mode ensemble", "Mode ensemble")
    fig, axes = plt.subplots(1, 2, figsize=(11, 4), sharey=True)
    for ax, fs, title in zip(axes, ["raw", "engineered"], ["Raw sensor features", "+ Engineered features"]):
        s = d[d.Features == fs]
        ax.barh(s["label"], s["PR-AUC"], color="#4c78a8" if fs == "raw" else "#2a9d8f")
        for y, v in enumerate(s["PR-AUC"]):
            ax.text(v + .01, y, f"{v:.3f}", va="center", fontsize=8)
        ax.set_title(title); ax.set_xlim(0, 1.05); ax.set_xlabel("PR-AUC (5-fold out-of-fold)")
    fig.suptitle("Binary failure prediction - development-set cross-validation")
    fig.tight_layout()
    return _save(fig, path)


def confusion(cm, path=None, title="Confusion matrix - hold-out test set"):
    fig, ax = plt.subplots(figsize=(4.4, 3.8))
    sns.heatmap(np.array(cm), annot=True, fmt="d", cmap="Blues", cbar=False, ax=ax,
                xticklabels=["No failure", "Failure"], yticklabels=["No failure", "Failure"])
    ax.set_xlabel("Predicted"); ax.set_ylabel("Actual"); ax.set_title(title, fontsize=10)
    return _save(fig, path)


def roc_pr(y_true, p_final, p_baseline, path=None):
    fig, (a1, a2) = plt.subplots(1, 2, figsize=(10, 4))
    for p, name, c in [(p_baseline, "Baseline (raw features, GB)", "#e76f51"),
                       (p_final, "Final (engineered, mode ensemble)", "#2a9d8f")]:
        fpr, tpr, _ = roc_curve(y_true, p)
        a1.plot(fpr, tpr, color=c, label=f"{name}  AUC={roc_auc_score(y_true, p):.3f}")
        pr, rc, _ = precision_recall_curve(y_true, p)
        a2.plot(rc, pr, color=c, label=f"{name}  AP={average_precision_score(y_true, p):.3f}")
    a1.plot([0, 1], [0, 1], "k--", lw=.8)
    a1.set(xlabel="False positive rate", ylabel="True positive rate", title="ROC curve (test set)")
    a2.set(xlabel="Recall", ylabel="Precision", title="Precision-recall curve (test set)", ylim=(0, 1.02))
    a1.legend(loc="lower right", fontsize=8); a2.legend(loc="lower left", fontsize=8)
    fig.tight_layout()
    return _save(fig, path)


def mode_importance(mode_models, path=None):
    fig, axes = plt.subplots(1, 4, figsize=(15, 3.8), sharex=True)
    for ax, m in zip(axes, F.MODES):
        pipe = mode_models[m]
        names = [n.split("__")[1] for n in pipe.named_steps["prep"].get_feature_names_out()]
        imp = pipe.named_steps["clf"].feature_importances_
        order = np.argsort(imp)[::-1][:6]
        ax.barh([names[i] for i in order][::-1], imp[order][::-1], color="#2a9d8f")
        ax.set_title(f"{m} - {F.MODE_NAMES[m]}", fontsize=9)
    fig.suptitle("Random-forest feature importance per failure mode")
    fig.tight_layout()
    return _save(fig, path)


def failure_modes(modes_df, path=None):
    d = modes_df[["Mode", "Precision", "Recall", "F1"]].set_index("Mode")
    fig, ax = plt.subplots(figsize=(6.5, 3.6))
    d.plot.bar(ax=ax, rot=0, color=["#4c78a8", "#f58518", "#2a9d8f"])
    ax.set_ylim(0, 1.08); ax.set_title("Failure-mode classifiers - test set"); ax.set_ylabel("score")
    for c in ax.containers:
        ax.bar_label(c, fmt="%.2f", fontsize=7)
    return _save(fig, path)
