"""The data branch layout: index.json and episodes/<n>.json, with schema validation."""
import hashlib
import json
import os
from datetime import datetime, timezone
from pathlib import Path

from jsonschema import Draft202012Validator

PIPELINE_DIR = Path(__file__).resolve().parent.parent
EPISODE_VALIDATOR = Draft202012Validator(json.loads((PIPELINE_DIR / "episode.schema.json").read_text()))
INDEX_VALIDATOR = Draft202012Validator(json.loads((PIPELINE_DIR / "index.schema.json").read_text()))


def episode_errors(data, number=None):
    """Schema problems of one episode, as readable strings. Empty means valid."""
    errors = [f"{'/'.join(map(str, e.path)) or '(root)'}: {e.message}" for e in EPISODE_VALIDATOR.iter_errors(data)]
    if number is not None and isinstance(data, dict) and data.get("episode") != number:
        errors.append(f"episode: expected {number}, got {data.get('episode')!r}")
    return errors


def episode_bytes(data):
    """The exact bytes published for an episode; the index sha is computed from these."""
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def sha256(content):
    return hashlib.sha256(content).hexdigest()


class DataDir:
    def __init__(self, root):
        self.root = Path(root)

    @property
    def index_path(self):
        return self.root / "index.json"

    def episode_path(self, number):
        return self.root / "episodes" / f"{number}.json"

    def load_index(self):
        if not self.index_path.exists():
            return {"updated": "1970-01-01T00:00:00Z", "episodes": []}
        return json.loads(self.index_path.read_text(encoding="utf-8"))

    def publish(self, index, data, date):
        """Writes one valid episode file and its index entry (in memory; call save_index after)."""
        content = episode_bytes(data)
        path = self.episode_path(data["episode"])
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content)
        entries = [e for e in index["episodes"] if e["episode"] != data["episode"]]
        entries.append({"episode": data["episode"], "date": date, "sha": sha256(content)})
        index["episodes"] = sorted(entries, key=lambda e: e["episode"])

    def save_index(self, index, now=None):
        now = now or datetime.now(timezone.utc)
        index["updated"] = now.strftime("%Y-%m-%dT%H:%M:%SZ")
        # Write a temp file and rename it, so a kill mid-write never leaves a truncated index.json behind.
        tmp = self.index_path.with_name("index.json.tmp")
        tmp.write_text(json.dumps(index, indent=2) + "\n", encoding="utf-8")
        os.replace(tmp, self.index_path)

    def _stray_files(self, index):
        """Temp files and episode files without an index entry (left behind when a run is killed mid-episode)."""
        listed = {self.episode_path(entry["episode"]) for entry in index["episodes"]}
        episodes = sorted((self.root / "episodes").glob("*.json"))
        return sorted(self.root.glob("*.tmp")) + [p for p in episodes if p not in listed]

    def tidy(self):
        """Gets the directory into a committable state after a killed run: deletes stray files, and drops index
        entries whose file is missing or broken (they are redone on a later run). Returns what it removed."""
        index = self.load_index()
        removed = self._stray_files(index)
        for path in removed:
            path.unlink()
        keep = []
        for entry in index["episodes"]:
            path = self.episode_path(entry["episode"])
            if self._entry_problems(entry):
                removed.append(path)
                path.unlink(missing_ok=True)
            else:
                keep.append(entry)
        if len(keep) != len(index["episodes"]):
            index["episodes"] = keep
            self.save_index(index)
        return [p.name for p in removed]

    def _entry_problems(self, entry):
        path = self.episode_path(entry["episode"])
        if not path.exists():
            return [f"{path.name}: listed in index.json but missing"]
        content = path.read_bytes()
        try:
            data = json.loads(content)
        except ValueError:
            return [f"{path.name}: not valid JSON"]
        problems = [f"{path.name}: {p}" for p in episode_errors(data, entry["episode"])]
        if sha256(content) != entry["sha"]:
            problems.append(f"{path.name}: sha does not match index.json")
        return problems

    def validate_all(self):
        """Problems in index.json and every episode file, as readable strings."""
        problems = []
        try:
            index = self.load_index()
        except ValueError as e:
            return [f"index.json: not valid JSON ({e})"]
        problems += [f"index.json: {e.message}" for e in INDEX_VALIDATOR.iter_errors(index)]
        if problems:
            return problems
        problems += [f"{p.name}: not listed in index.json" for p in self._stray_files(index)]
        for entry in index["episodes"]:
            problems += self._entry_problems(entry)
        return problems
