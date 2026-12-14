"""Generate 16x16 RGB features for own-team sprites; run in extraction directory."""

from preview_corpus import DATA, artworks, decode
import cv2
import json
import numpy as np
import struct


def samples():
    entries = json.loads((DATA / "localization/zh-Hans.json").read_text("utf8"))
    ids = {
        e["showdownId"]: e["canonicalId"]
        for e in entries
        if e["entityType"] == "species"
    }
    rows = []
    for key, (name, _, path) in artworks().items():
        if name not in ids:
            continue
        icon = decode(path)[:, :, [2, 1, 0, 3]].astype(float)
        alpha = icon[:, :, 3:] / 255
        y = (np.arange(len(icon)) + 0.5) / len(icon)
        mix = np.clip((y - 0.29) / 0.25, 0, 1)[:, None, None]
        bg = np.array([251, 235, 201]) * (1 - mix) + np.array([107, 92, 178]) * mix
        rgb = icon[:, :, :3] * alpha + bg * (1 - alpha)
        rows.append(
            (
                ids[name],
                cv2.resize(rgb, (16, 16), interpolation=cv2.INTER_AREA)
                .round()
                .astype("uint8"),
            )
        )
    assert {s for s, _ in rows} == set(ids.values())
    return rows


if __name__ == "__main__":
    rows = samples()
    with (DATA.parents[1] / "android-app/app/src/main/assets/own-grid.bin").open(
        "wb"
    ) as out:
        out.write(struct.pack(">I", len(rows)))
        for name, features in rows:
            out.write(
                struct.pack(">H", len(name)) + name.encode("ascii") + features.tobytes()
            )
