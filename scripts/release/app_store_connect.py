"""Requests to App Store Connect.

APP_STORE_KEY, APP_STORE_KEY_ID and APP_STORE_ISSUER_ID are an API key with the
App Manager role.
"""

import os
import time

from store_api import call, signed_token

HOST = os.environ.get("APP_STORE_HOST", "https://api.appstoreconnect.apple.com")


def ask(method, path, query=None, body=None):
    # Apple refuses a token that lasts over 20 minutes, and processing can take longer.
    now = int(time.time())
    header = {"alg": "ES256", "kid": os.environ["APP_STORE_KEY_ID"], "typ": "JWT"}
    claims = {
        "iss": os.environ["APP_STORE_ISSUER_ID"],
        "iat": now,
        "exp": now + 600,
        "aud": "appstoreconnect-v1",
    }
    token = signed_token(header, claims, os.environ["APP_STORE_KEY"])
    return call(method, HOST + path, token, query, body and {"data": body}).get("data")


def link(kind, identifier):
    return {"data": {"type": kind, "id": identifier}}
