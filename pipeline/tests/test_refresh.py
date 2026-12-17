import json
import tempfile
import unittest
from pathlib import Path

from hft.refresh import MAX_ATTEMPTS, merge_detail, needs_refresh, pending_items, refresh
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

    def claude_with_detail(self, prompt):
        self.prompts.append(prompt)
        number = int(prompt.split("episode: ")[1].split("\n")[0])
        data = valid_episode(number)
        data["title_nl"] = "Een andere titel"
        data["tickers"][0].update(sentiment="negative", note_nl="Anders.", detail_nl="Tom houdt het als waarde-idee.",
                                  quote="still likes it as a value idea")
        data["tickers"].append({"ticker": "NEW", "sentiment": "positive", "note_nl": "Nieuw."})
        return json.dumps(data)

    def run_refresh(self, limit=5, run=None):
        return refresh(self.data, limit, get=lambda _url: fixture("page.html"), run=run or self.claude_with_detail,
                       captions=lambda _vid: [], log=lambda _: None)

    def test_only_episodes_without_detail_newest_first(self):
        self.assertEqual([102, 101], [i.episode for i in pending_items(self.store, self.store.load_index())])
        self.assertFalse(needs_refresh({"tickers": []}))

    def test_only_the_detail_fields_are_taken_over(self):
        before = json.loads(self.store.episode_path(102).read_text())
        self.assertEqual(([102], {}, set()), self.run_refresh(limit=1))
        after = json.loads(self.store.episode_path(102).read_text())
        self.assertEqual("Tom houdt het als waarde-idee.", after["tickers"][0].pop("detail_nl"))
        self.assertEqual("still likes it as a value idea", after["tickers"][0].pop("quote"))
        self.assertEqual(before, after)  # sentiment, note, title and ticker list unchanged
        self.assertEqual([102], self.store.load_index()["detail_refreshed"])
        self.assertEqual([], self.store.validate_all())

    def test_each_episode_is_done_once(self):
        self.run_refresh()
        self.run_refresh()
        self.assertEqual(2, len(self.prompts))  # 102 and 101; nothing left after that

    def test_failure_keeps_the_file_and_is_retried_until_given_up(self):
        before = self.store.episode_path(101).read_bytes()
        for run in range(MAX_ATTEMPTS):
            refreshed, failed, errors = self.run_refresh(run=lambda prompt: "no json")
            self.assertEqual({101, 102}, errors)
            self.assertEqual(([], [101, 102]), (refreshed, sorted(failed)))
            pending = [i.episode for i in pending_items(self.store, self.store.load_index())]
            self.assertEqual([] if run == MAX_ATTEMPTS - 1 else [102, 101], pending)
        self.assertEqual(before, self.store.episode_path(101).read_bytes())
        self.assertNotIn("refresh_attempts", self.store.load_index())
        self.assertEqual([], self.store.validate_all())

    def test_a_summary_without_detail_is_a_failed_try(self):
        refreshed, failed, errors = self.run_refresh(limit=1, run=lambda prompt: json.dumps(valid_episode(102)))
        self.assertEqual(([], [102], set()), (refreshed, list(failed), errors))  # retried, but not an error
        self.assertEqual({"102": 1}, self.store.load_index()["refresh_attempts"])
        self.assertEqual([102, 101], [i.episode for i in pending_items(self.store, self.store.load_index())])

    def test_progress_is_saved_after_each_episode(self):
        def claude_then_killed(prompt):
            if "episode: 101" in prompt:
                raise KeyboardInterrupt  # stands in for the step being killed by its timeout
            return self.claude_with_detail(prompt)

        with self.assertRaises(KeyboardInterrupt):
            self.run_refresh(run=claude_then_killed)
        self.assertEqual([102], self.store.load_index()["detail_refreshed"])
        self.assertEqual({"101": 1}, self.store.load_index()["refresh_attempts"])  # the killed try counts
        self.assertEqual({"101": 1}, self.store.load_index()["refresh_attempts"])  # the killed try counts
        self.assertEqual([], self.store.validate_all())

    def test_merge_matches_symbols_and_ignores_blank_fields(self):
        published = {"tickers": [{"ticker": "ASML.AS", "sentiment": "neutral", "note_nl": "x"}]}
        fresh = {"tickers": [{"ticker": "asml.as", "detail_nl": "Meer.", "quote": " "}],
                 "video_url": "https://www.youtube.com/watch?v=AAAAAAAAAAA"}
        merged = merge_detail(published, fresh)
        self.assertEqual({"ticker": "ASML.AS", "sentiment": "neutral", "note_nl": "x", "detail_nl": "Meer."},
                         merged["tickers"][0])
        self.assertEqual("https://www.youtube.com/watch?v=AAAAAAAAAAA", merged["video_url"])
        self.assertNotIn("detail_nl", published["tickers"][0])


class MainExitCodeTest(unittest.TestCase):
    def test_real_failures_exit_1_but_no_detail_does_not(self):
        from unittest import mock

        from hft import refresh as module

        with tempfile.TemporaryDirectory() as tmp:
            with mock.patch.object(module, "refresh", return_value=([], {101: "x"}, {101})):
                self.assertEqual(1, module.main([tmp]))
            with mock.patch.object(module, "refresh", return_value=([], {101: "no detail"}, set())):
                self.assertEqual(0, module.main([tmp]))
