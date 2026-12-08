"""App Store Connect preparation for the TestFlight workflow (runs on CI only).

Registers the bundle id if it is missing, then checks whether the app record exists.
Apple's API cannot create app records: that one step is done once on the App Store Connect website.
Reads the API key from the environment (P8, KEY_ID, ISSUER) and never prints it.
Prints exactly one line to stdout for $GITHUB_OUTPUT: app=true or app=false. Messages go to stderr.
usage: python3 tools/asc_prepare.py <bundle-id> <name>
"""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

import jwt  # PyJWT (with cryptography for ES256)

API = "https://api.appstoreconnect.apple.com/v1"


def token() -> str:
    now = int(time.time())
    return jwt.encode(
        {"iss": os.environ["ISSUER"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
        os.environ["P8"],
        algorithm="ES256",
        headers={"kid": os.environ["KEY_ID"], "typ": "JWT"},
    )


def call(method: str, path: str, body=None):
    req = urllib.request.Request(API + path, method=method)
    req.add_header("Authorization", "Bearer " + token())
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, data=data, timeout=60) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")


def log(msg: str) -> None:
    print(msg, file=sys.stderr)


def main() -> int:
    bundle, name = sys.argv[1], sys.argv[2]
    q = urllib.parse.urlencode({"filter[identifier]": bundle, "filter[platform]": "IOS"})
    st, res = call("GET", "/bundleIds?" + q)
    if st != 200:
        log(f"bundleIds lookup failed: HTTP {st} {json.dumps(res.get('errors', res))[:600]}")
        return 1
    exact = [b for b in res.get("data", []) if b["attributes"]["identifier"] == bundle]
    if exact:
        log(f"bundle id {bundle} is registered ({exact[0]['id']})")
    else:
        st, res = call("POST", "/bundleIds", {"data": {"type": "bundleIds", "attributes": {
            "identifier": bundle, "name": name, "platform": "IOS"}}})
        if st not in (200, 201):
            log(f"bundle id registration failed: HTTP {st} {json.dumps(res.get('errors', res))[:600]}")
            return 1
        log(f"bundle id {bundle} registered now ({res['data']['id']})")

    st, res = call("GET", "/apps?" + urllib.parse.urlencode({"filter[bundleId]": bundle}))
    if st != 200:
        log(f"apps lookup failed: HTTP {st} {json.dumps(res.get('errors', res))[:600]}")
        return 1
    apps = [a for a in res.get("data", []) if a["attributes"].get("bundleId") == bundle]
    if apps:
        a = apps[0]
        log(f"app record found: {a['attributes'].get('name')} (Apple ID {a['id']}, SKU {a['attributes'].get('sku')})")
        print("app=true")
    else:
        log(f"::warning::No App Store Connect app record for {bundle} yet. Create it once on "
            f"appstoreconnect.apple.com > Apps > + > New App (bundle id {bundle}), then run this workflow again.")
        print("app=false")
    return 0


if __name__ == "__main__":
    sys.exit(main())
