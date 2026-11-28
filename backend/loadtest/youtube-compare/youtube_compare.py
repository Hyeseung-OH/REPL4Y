# YouTube 매칭 품질 비교(수정 전 3f9527e와 현재)의 선곡, 녹화, 판정 자료를 만든다.
# backend 폴더에서 실행: python loadtest/youtube-compare/youtube_compare.py <명령> [--execute]
# 외부 API는 --execute를 붙이고 녹화 파일이 없을 때만 호출한다. API 키는 저장하지 않는다.
import argparse
import csv
import html
import json
import random
import sys
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from pathlib import Path

# 개발 DB의 장르 항목에서 GenreTagResolver 순서의 첫 번째 태그
TAGS = ["korean indie", "krnb", "electronic", "folk", "soul"]
SONGS_PER_TAG = 6
POOL_SIZE = 30  # LastFmService.TOP_CANDIDATE_POOL_SIZE
SEED = 20261127
VERSIONS = ["before", "after"]
JUDGMENTS = ["성공", "성공(공연)", "오매칭"]
LASTFM_URL = "https://ws.audioscrobbler.com/2.0/"
SEARCH_URL = "https://www.googleapis.com/youtube/v3/search"
VIDEOS_URL = "https://www.googleapis.com/youtube/v3/videos"


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")


def env(name):
    for line in Path(".env").read_text(encoding="utf-8").splitlines():
        if line.startswith(name + "="):
            return line.split("=", 1)[1].strip()
    sys.exit(f".env에 {name}이 없습니다")


# 녹화가 있으면 그대로 쓰고, 없으면 --execute일 때만 1회 호출한다. 오류가 나면 재시도 없이 멈춘다.
def record(path, url, params, key_param, key_env, execute):
    if path.exists():
        return load(path)["response"]
    if not execute:
        print(f"호출 예정: {path.name} {params}")
        return None
    key = env(key_env)
    query = urllib.parse.urlencode({**params, key_param: key})
    try:
        with urllib.request.urlopen(f"{url}?{query}", timeout=15) as res:
            body = res.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        detail = e.read().decode("utf-8", "replace").replace(key, "<key>")
        sys.exit(f"중단: {path.name} HTTP {e.code} {detail[:500]}")
    except OSError as e:
        sys.exit(f"중단: {path.name} {str(e).replace(key, '<key>')}")
    response = json.loads(body)
    if key in body or "error" in response:
        sys.exit(f"중단: {path.name} 저장할 수 없는 응답 {body.replace(key, '<key>')[:500]}")
    save(path, {"params": params, "response": response})
    print(f"녹화: {path.name}")
    return response


def lastfm_path(directory, tag):
    return directory / "lastfm" / f"{tag.replace(' ', '-')}.json"


def lastfm(directory, execute):
    for tag in TAGS:
        params = {"method": "tag.getTopTracks", "tag": tag, "limit": 50, "page": 1, "format": "json"}
        record(lastfm_path(directory, tag), LASTFM_URL, params, "api_key", "LASTFM_API_KEY", execute)


def clean(value):
    return " ".join(value.split()) if value else ""


# MusicRecommendationService.normalizeKey와 같은 방식의 아티스트 중복 판정
def artist_key(value):
    text = unicodedata.normalize("NFD", value)
    text = "".join(c for c in text if not unicodedata.category(c).startswith("M"))
    return " ".join("".join(c if c.isalnum() else " " for c in text).lower().split())


def select(directory, execute):
    output = directory / "songs.json"
    if output.exists():
        sys.exit(f"이미 있음: {output}")
    rng = random.Random(SEED)
    used, songs = set(), []
    for tag in TAGS:
        tracks = load(lastfm_path(directory, tag))["response"]["tracks"]["track"][:POOL_SIZE]
        pool = [(clean((t.get("artist") or {}).get("name")), clean(t.get("name"))) for t in tracks]
        pool = [(artist, title) for artist, title in pool if artist and title]
        rng.shuffle(pool)
        picked = 0
        for artist, title in pool:
            if picked == SONGS_PER_TAG or artist_key(artist) in used:
                continue
            used.add(artist_key(artist))
            songs.append({"id": f"{len(songs) + 1:02d}", "tag": tag, "artist": artist, "title": title})
            picked += 1
        if picked < SONGS_PER_TAG:
            sys.exit(f"{tag}: {picked}곡만 선정됨")
    save(output, songs)
    for song in songs:
        print(song["id"], song["tag"], "|", song["artist"], "-", song["title"])


# 각 버전의 YouTubeClient가 보내는 요청 (key 제외)
def search_params(version, song):
    # 앱은 q의 +를 인코딩하지 않아 서버에는 공백으로 전달된다. 앱이 보내는 값과 같게 만든다.
    artist, title = song["artist"].replace("+", " "), song["title"].replace("+", " ")
    if version == "before":
        return {"part": "id", "q": f"{artist} - {title}", "order": "viewCount",
                "type": "video", "maxResults": "1"}
    return {"part": "id,snippet", "q": f"{artist} {title} official", "order": "relevance",
            "type": "video", "maxResults": "10"}


def search_path(directory, version, song):
    return directory / "search" / f"{version}-{song['id']}.json"


def search(directory, execute):
    songs = load(directory / "songs.json")
    if len(songs) > len(TAGS) * SONGS_PER_TAG:
        sys.exit(f"곡이 너무 많음: {len(songs)}")
    missing = sum(not search_path(directory, v, s).exists() for v in VERSIONS for s in songs)
    videos = directory / "videos.json"
    print(f"남은 검색 {missing}회, videos.list {0 if videos.exists() else 1}회 "
          f"= {missing * 100 + (0 if videos.exists() else 1)} unit")
    before_ids, before_done = [], True
    for version in VERSIONS:
        for song in songs:
            params = search_params(version, song)
            response = record(search_path(directory, version, song), SEARCH_URL, params,
                              "key", "YOUTUBE_API_KEY", execute)
            if response is None:
                before_done = before_done and version != "before"
                continue
            save(directory / "mappings" / f"{version}-{song['id']}.json", {
                "request": {"method": "GET", "urlPath": "/youtube/v3/search",
                            "queryParameters": {k: {"equalTo": v} for k, v in params.items()}},
                "response": {"status": 200, "headers": {"Content-Type": "application/json"},
                             "jsonBody": response}})
            if version == "before":
                before_ids += [item["id"]["videoId"] for item in response.get("items", [])[:1]]
    if before_done and before_ids:
        record(videos, VIDEOS_URL, {"part": "snippet", "id": ",".join(before_ids)},
               "key", "YOUTUBE_API_KEY", execute)


def results(directory, version):
    lines = (directory / f"results-{version}.tsv").read_text(encoding="utf-8").splitlines()
    return dict(line.split("\t") for line in lines)


# 버전을 알 수 없게 (곡, videoId)를 중복 없이 섞은 판정표를 만든다.
def sheet(directory, execute):
    output = directory / "blind.tsv"
    if output.exists():
        sys.exit(f"이미 있음: {output}")
    songs = {s["id"]: s for s in load(directory / "songs.json")}
    snippets = {}
    for song in songs.values():
        for item in load(search_path(directory, "after", song))["response"].get("items", []):
            snippets[item["id"]["videoId"]] = item["snippet"]
    if (directory / "videos.json").exists():
        for item in load(directory / "videos.json")["response"].get("items", []):
            snippets.setdefault(item["id"], item["snippet"])
    pairs = sorted({(sid, vid) for v in VERSIONS for sid, vid in results(directory, v).items() if vid})
    random.Random(SEED).shuffle(pairs)
    mapping = {}
    with output.open("w", encoding="utf-8-sig", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        writer.writerow(["번호", "아티스트", "곡명", "영상 제목", "채널", "URL", "판정", "메모"])
        for number, (sid, vid) in enumerate(pairs, 1):
            snippet = snippets.get(vid, {})
            mapping[f"{number:02d}"] = [sid, vid]
            writer.writerow([f"{number:02d}", songs[sid]["artist"], songs[sid]["title"],
                             html.unescape(snippet.get("title", "")),
                             html.unescape(snippet.get("channelTitle", "")),
                             f"https://www.youtube.com/watch?v={vid}", "", ""])
    save(directory / "blind-map.json", mapping)
    print(f"판정 대상 {len(pairs)}건: {output}")


def tally(directory, execute):
    mapping = load(directory / "blind-map.json")
    judged = {}
    with (directory / "blind.tsv").open(encoding="utf-8-sig", newline="") as file:
        for row in csv.DictReader(file, delimiter="\t"):
            if row["판정"] not in JUDGMENTS:
                sys.exit(f"{row['번호']}: 판정은 {JUDGMENTS} 중 하나")
            judged[tuple(mapping[row["번호"]])] = row["판정"]
    for version in VERSIONS:
        counts = Counter(judged[(sid, vid)] if vid else "실패" for sid, vid in results(directory, version).items())
        print(version, {label: counts[label] for label in JUDGMENTS + ["실패"]}, "합계", sum(counts.values()))


if __name__ == "__main__":
    commands = {"lastfm": lastfm, "select": select, "search": search, "sheet": sheet, "tally": tally}
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=commands)
    parser.add_argument("--dir", type=Path, default=Path("docs/raw/youtube-compare"))
    parser.add_argument("--execute", action="store_true", help="외부 API를 실제로 호출")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    commands[args.command](args.dir, args.execute)
