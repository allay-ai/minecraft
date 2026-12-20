#!/usr/bin/env python3
"""
Sends a scenario to the Hammerspoon director (director.lua) and waits until it has played. Standard library only.

  python3 -I .claude/skills/drive-client/director.py run scene.json        # a file, a JSON literal, or - for stdin
  python3 -I .claude/skills/drive-client/director.py run '[{"focus":true},{"key":"e"}]'
  python3 -I .claude/skills/drive-client/director.py point '{"slot":13,"rows":6}'
  python3 -I .claude/skills/drive-client/director.py where
  python3 -I .claude/skills/drive-client/director.py stop

Prints one JSON line. Exit code 0 means every step played.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request

URL = "http://127.0.0.1:7777"
TOKEN = os.path.expanduser("~/.hammerspoon/director.token")


def call(path, body=None):
    try:
        with open(TOKEN) as f:
            token = f.read().strip()
    except FileNotFoundError:
        sys.exit("director: no token, so Hammerspoon hasn't loaded director.lua (open -a Hammerspoon)")
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(URL + path, data=data, method="GET" if data is None else "POST",
                                     headers={"X-Token": token, "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            return json.load(response)
    except urllib.error.HTTPError as e:
        return json.load(e)
    except urllib.error.URLError as e:
        sys.exit(f"director: Hammerspoon doesn't answer on {URL} ({e.reason})")


def load(arg):
    if arg == "-":
        return json.load(sys.stdin)
    if arg.lstrip().startswith(("[", "{")):
        return json.loads(arg)
    with open(arg) as f:
        return json.load(f)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    command = sys.argv[1]
    if command == "run" and len(sys.argv) > 2:
        result = call("/run", load(sys.argv[2]))
        while result.get("status") == "running":
            time.sleep(0.2)
            result = call("/status")
    elif command == "point" and len(sys.argv) > 2:
        result = call("/point", load(sys.argv[2]))
    elif command in ("where", "status"):
        result = call("/" + command)
    elif command == "stop":
        result = call("/stop", {})
    else:
        sys.exit(__doc__)
    print(json.dumps(result, ensure_ascii=False))
    sys.exit(1 if result.get("error") else 0)


main()
