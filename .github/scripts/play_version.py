import os
import re
import sys


def next_version(tags, first_code):
    if not re.fullmatch(r"[1-9][0-9]{0,9}", first_code):
        raise ValueError("Set PLAY_FIRST_VERSION_CODE to the first versionCode allowed by Play Console.")

    ordinal = 0
    for tag in tags:
        match = re.fullmatch(r"play-v([1-9][0-9]*)\.0\.([1-9]|10)", tag)
        if match:
            major, patch = map(int, match.groups())
            ordinal = max(ordinal, (major - 1) * 10 + patch)

    major, patch = divmod(ordinal, 10)
    name = f"{major + 1}.0.{patch + 1}"
    code = int(first_code) + ordinal
    if code > 2_100_000_000:
        raise ValueError("Next versionCode exceeds the Google Play limit.")
    return name, code


if __name__ == "__main__":
    try:
        name, code = next_version(sys.stdin.read().splitlines(), os.environ.get("PLAY_FIRST_VERSION_CODE", ""))
    except ValueError as error:
        sys.exit(str(error))
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        print(f"name={name}\ncode={code}\ntag=play-v{name}", file=output)
