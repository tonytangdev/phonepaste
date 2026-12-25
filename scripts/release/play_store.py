"""Releases a signed bundle in Google Play.

    play_store.py BUNDLE VERSION TRACK WHATS_NEW_FILE

PLAY_SERVICE_ACCOUNT_JSON holds the key of a service account that the Play
Console lets release this app.
"""

import json
import os
import sys
import time
from pathlib import Path

from store_api import call, signed_token

PACKAGE = "io.github.tonytangdev.phonepaste"
HOST = os.environ.get("PLAY_HOST", "https://androidpublisher.googleapis.com")
APP = f"/androidpublisher/v3/applications/{PACKAGE}/edits"


def access_token():
    account = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    now = int(time.time())
    claims = {
        "iss": account["client_email"],
        "scope": "https://www.googleapis.com/auth/androidpublisher",
        "aud": account["token_uri"],
        "iat": now,
        "exp": now + 3600,
    }
    assertion = signed_token({"alg": "RS256", "typ": "JWT"}, claims, account["private_key"])
    grant = {"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer", "assertion": assertion}
    return call("POST", account["token_uri"], body=grant)["access_token"]


def main():
    bundle, version, track, whats_new = sys.argv[1:]
    token = access_token()

    # Nothing in an edit counts until it is committed, so a run that stops half
    # way leaves the store as it was.
    edit = call("POST", HOST + APP, token, body={})["id"]
    uploaded = call(
        "POST",
        f"{HOST}/upload{APP}/{edit}/bundles",
        token,
        query={"uploadType": "media"},
        body=Path(bundle).read_bytes(),
        content_type="application/octet-stream",
    )
    language = call("GET", f"{HOST}{APP}/{edit}/details", token)["defaultLanguage"]
    release = {
        "name": version,
        "versionCodes": [str(uploaded["versionCode"])],
        "status": "completed",
        "releaseNotes": [{"language": language, "text": Path(whats_new).read_text().strip()}],
    }
    call("PUT", f"{HOST}{APP}/{edit}/tracks/{track}", token, body={"track": track, "releases": [release]})
    call("POST", f"{HOST}{APP}/{edit}:commit", token)
    print(f"Google Play has {version} ({uploaded['versionCode']}) for the track {track}.")


main()
