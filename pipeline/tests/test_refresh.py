import json
import tempfile
import unittest
from pathlib import Path

from hft.refresh import needs_refresh, pending_items, refresh
from hft.store import DataDir
from tests.test_pipeline import fixture, valid_episode


class RefreshTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.data = Path(self.tmp.name)
        self.store = DataDir(self.data)
        index = self.store.load_index()
        for number in (101, 102, 103):
            episode = valid_episode(number)
            if number == 103:
                episode["tickers"][0]["detail_nl"] = "Al gedaan."
            self.store.publish(index, episode, episode["date"])
        self.store.save_index(index)
        self.prompts = []

    def tearDown(self):
        self.tmp.cleanup()

    def get(self, url):
        return fixture("page.html")

    def claude_with_detail(self, prompt):
        self.prompts.append(prompt)
        number = int(prompt.split("episode: ")[1].split("\n")[0])
        data = valid_episode(number)
        data["tickers"][0]["detail_nl"] = "Tom houdt het aandeel als waarde-idee."
        data["tickers"][0]["quote"] = "still likes it as a value idea"
        return json.dumps(data)

    def run_refresh(self, limit=5, run=None):
        def process_items(items, data_dir, **kwargs):
            from hft.run import process

            return process(items, data_dir, run=run or self.claude_with_detail, **kwargs)

        return refresh(self.data, limit, get=self.get, process_items=process_items, log=lambda _: None)

    def test_only_episodes_without_detail_newest_first(self):
        self.assertEqual([102, 101], [i.episode for i in pending_items(self.store, self.store.load_index())])
        self.assertFalse(needs_refresh({"tickers": []}))

    def test_refresh_publishes_detail_and_records_each_episode_once(self):
        published, failed = self.run_refresh(limit=1)
        self.assertEqual(([102], {}), (published, failed))
        stored = json.loads(self.store.episode_path(102).read_text())
        self.assertEqual("still likes it as a value idea", stored["tickers"][0]["quote"])
        self.assertEqual([102], self.store.load_index()["detail_refreshed"])
        self.assertEqual([], self.store.validate_all())
        self.run_refresh()
        self.run_refresh()
        self.assertEqual(2, len(self.prompts))  # 102 and then 101; nothing left after that

    def test_failed_refresh_keeps_the_file_and_is_not_retried(self):
        before = self.store.episode_path(101).read_bytes()
        published, failed = self.run_refresh(run=lambda prompt: '{"title_nl": "kapot"}')
        self.assertEqual([], published)
        self.assertEqual([101, 102], sorted(failed))
        self.assertEqual(before, self.store.episode_path(101).read_bytes())
        self.assertEqual([], pending_items(self.store, self.store.load_index()))
        self.assertEqual([], self.store.validate_all())
