import json
import tempfile
import unittest
import urllib.error

from hft.backfill import MAX_ATTEMPTS, SITE, NotFound, backfill, find_episode, next_numbers
from hft.store import DataDir


def index(published=(), skipped=(), daily_from=300):
    data = {"updated": "1970-01-01T00:00:00Z", "episodes": [{"episode": n, "date": "2025-01-01", "sha": "0" * 64} for n in published]}
    if skipped:
        data["skipped"] = list(skipped)
    if daily_from is not None:
        data["daily_from"] = daily_from
    return data


class NextNumbersTest(unittest.TestCase):
    def test_newest_first_below_the_daily_range(self):
        self.assertEqual([299, 298, 297], next_numbers(index(), start=270, limit=3))

    def test_done_and_skipped_numbers_are_left_out(self):
        self.assertEqual([297, 295], next_numbers(index(published=[299, 296], skipped=[298]), start=295, limit=10))

    def test_missing_numbers_in_the_middle_are_picked_up(self):
        published = [n for n in range(280, 300) if n != 290]
        self.assertEqual([290, 279], next_numbers(index(published=published), start=279, limit=10))

    def test_done_when_the_range_is_complete(self):
        self.assertEqual([], next_numbers(index(published=range(270, 300)), start=270, limit=10))

    def test_lower_start_extends_the_range_back(self):
        self.assertEqual([269, 268], next_numbers(index(published=range(270, 300)), start=268, limit=10))

    def test_nothing_before_the_daily_run_set_its_floor(self):
        self.assertEqual([], next_numbers(index(daily_from=None), start=270, limit=10))


def rest_answer(*posts):
    return json.dumps([{"link": link, "date": date, "title": {"rendered": title}} for link, date, title in posts])


class FindEpisodeTest(unittest.TestCase):
    def test_rest_search_finds_the_real_slug(self):
        answers = {
            "rest": rest_answer(
                (f"{SITE}/some-other-videocast-episode-2990/", "2025-03-01T10:00:00", "Wrong"),
                (f"{SITE}/markets-rally-videocast-episode-299/", "2025-02-27T10:00:00", "Markets &amp; more: Episode 299"),
            ),
        }
        found = find_episode(299, lambda url: answers["rest"])
        self.assertEqual(f"{SITE}/markets-rally-videocast-episode-299/", found.url)
        self.assertEqual("2025-02-27", found.date)
        self.assertEqual("Markets & more: Episode 299", found.title)

    def test_falls_back_to_the_search_page_and_reads_the_date(self):
        def get(url):
            if "wp-json" in url:
                raise urllib.error.HTTPError(url, 404, "Not Found", None, None)
            if "?s=" in url:
                return f'<a href="{SITE}/x-videocast-episode-29/">no</a><a href="{SITE}/tech-videocast-episode-299/">yes</a>'
            return '<title>Tech: Episode 299</title><meta property="article:published_time" content="2025-02-27T08:00:00+00:00">'

        found = find_episode(299, get)
        self.assertEqual(f"{SITE}/tech-videocast-episode-299/", found.url)
        self.assertEqual("2025-02-27", found.date)

    def test_no_page_anywhere_is_not_found(self):
        neighbours = rest_answer((f"{SITE}/x-videocast-episode-298/", "2025-02-20T10:00:00", "Episode 298"))

        def get(url):
            return neighbours if "wp-json" in url else "<html>no results</html>"

        with self.assertRaises(NotFound):
            find_episode(299, get)

    def test_an_empty_rest_answer_never_leads_to_a_skip(self):
        def get(url):
            return "[]" if "wp-json" in url else "<html>bot check</html>"

        with self.assertRaises(ValueError):
            find_episode(299, get)

    def test_a_network_error_is_not_a_missing_episode(self):
        def get(url):
            raise OSError("offline")

        with self.assertRaises(OSError):
            find_episode(299, get)

    def test_rest_unavailable_and_no_search_hit_is_retried_not_skipped(self):
        def get(url):
            if "wp-json" in url:
                raise urllib.error.HTTPError(url, 404, "Not Found", None, None)
            return "<html>no results</html>"

        with self.assertRaises(ValueError):
            find_episode(299, get)


class BackfillTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.store = DataDir(self.tmp.name)
        self.store.save_index(index(published=[], daily_from=273))
        self.processed = []

    def tearDown(self):
        self.tmp.cleanup()

    def fake_process(self, fail=()):
        def run(items, data_dir, get, select):
            chosen = select(items, None, None)
            self.processed.append([i.episode for i in chosen])
            store = DataDir(data_dir)
            idx = store.load_index()
            ok = [i.episode for i in chosen if i.episode not in fail]
            idx["episodes"] += [{"episode": n, "date": "2025-01-01", "sha": "0" * 64} for n in ok]
            store.save_index(idx)
            return ok, {n: "boom" for n in fail if n in [i.episode for i in chosen]}

        return run

    @staticmethod
    def site(missing=()):
        def get(url):
            number = int(url.split("episode+")[1].split("&")[0]) if "episode+" in url else None
            if number in missing:
                other = number + 1000
                return rest_answer((f"{SITE}/x-videocast-episode-{other}/", "2025-01-01T00:00:00", "Other")) if "wp-json" in url else "<html></html>"
            return rest_answer((f"{SITE}/t-videocast-episode-{number}/", "2025-01-01T00:00:00", f"Episode {number}"))

        return get

    def test_a_missing_number_is_retried_and_skipped_only_after_max_attempts(self):
        for run in range(MAX_ATTEMPTS):
            published, failed, skipped = backfill(
                self.tmp.name, start=270, limit=10, get=self.site(missing={271}), process_items=self.fake_process(), log=lambda _: None
            )
            self.assertEqual({} if run == MAX_ATTEMPTS - 1 else {271: "no episode page found"}, failed)
            self.assertEqual([271] if run == MAX_ATTEMPTS - 1 else [], skipped)
        self.assertEqual([272, 270], self.processed[0])
        idx = self.store.load_index()
        self.assertEqual([271], idx["skipped"])
        self.assertNotIn("backfill_attempts", idx)
        self.assertEqual([], next_numbers(idx, 270, 10))

    def test_a_number_process_skipped_itself_leaves_no_attempts_behind(self):
        def process_that_skips(items, data_dir, get, select):
            store = DataDir(data_dir)
            idx = store.load_index()
            idx["skipped"] = sorted(set(idx.get("skipped", [])) | {272})
            store.save_index(idx)
            return [], {272: "no show notes"}

        _, failed, skipped = backfill(self.tmp.name, start=272, limit=10, get=self.site(), process_items=process_that_skips, log=lambda _: None)
        self.assertEqual({}, failed)  # a final outcome, so the workflow stays green
        idx = self.store.load_index()
        self.assertEqual([272], idx["skipped"])
        self.assertNotIn("backfill_attempts", idx)
        self.assertEqual([], skipped)

    def test_a_number_that_keeps_failing_is_skipped_after_max_attempts(self):
        for run in range(MAX_ATTEMPTS):
            _, failed, skipped = backfill(
                self.tmp.name, start=272, limit=10, get=self.site(), process_items=self.fake_process(fail={272}), log=lambda _: None
            )
            self.assertEqual({} if run == MAX_ATTEMPTS - 1 else {272: "boom"}, failed)
        self.assertEqual([272], skipped)
        idx = self.store.load_index()
        self.assertEqual([272], idx["skipped"])
        self.assertNotIn("backfill_attempts", idx)
        self.assertEqual([], self.store.validate_all())

    def test_attempts_are_kept_in_the_index_between_runs(self):
        backfill(self.tmp.name, start=272, limit=10, get=self.site(), process_items=self.fake_process(fail={272}), log=lambda _: None)
        idx = self.store.load_index()
        self.assertEqual({"272": 1}, idx["backfill_attempts"])
        self.assertEqual([], self.store.validate_all())
        backfill(self.tmp.name, start=272, limit=10, get=self.site(), process_items=self.fake_process(), log=lambda _: None)
        self.assertNotIn("backfill_attempts", self.store.load_index())


if __name__ == "__main__":
    unittest.main()
