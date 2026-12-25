"""What talking to both stores has in common.

Only Python's own library and openssl: this runs where the keys are.
"""

import base64
import json
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request

UPLOAD_SECONDS = 600


def base64url(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=")


def signed_token(header, claims, private_key):
    """A JSON Web Token, signed with a key in PEM text."""
    content = b".".join(base64url(json.dumps(part).encode()) for part in (header, claims))
    with tempfile.NamedTemporaryFile() as key:
        key.write(private_key.encode())
        key.flush()
        signature = subprocess.run(
            ["openssl", "dgst", "-sha256", "-sign", key.name],
            input=content,
            stdout=subprocess.PIPE,
            check=True,
        ).stdout
    if header["alg"] == "ES256":
        signature = raw_signature(signature)
    return (content + b"." + base64url(signature)).decode()


def raw_signature(der):
    """The two numbers of a P-256 signature: openssl wraps them in DER, tokens do not."""
    numbers = b""
    position = 2
    for _ in range(2):
        length = der[position + 1]
        number = der[position + 2 : position + 2 + length]
        numbers += number.lstrip(b"\0").rjust(32, b"\0")
        position += 2 + length
    return numbers


def call(method, url, token=None, query=None, body=None, content_type="application/json"):
    """Sends one request and returns the answer. The run stops when the store refuses."""
    if query:
        url += "?" + urllib.parse.urlencode(query)
    if body is not None and not isinstance(body, bytes):
        body = json.dumps(body).encode()
    request = urllib.request.Request(url, data=body, method=method)
    if body is not None:
        request.add_header("Content-Type", content_type)
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(request, timeout=UPLOAD_SECONDS) as answer:
            text = answer.read()
    except urllib.error.HTTPError as error:
        path = urllib.parse.urlsplit(url).path
        sys.exit(f"{method} {path} was refused ({error.code}):\n{error.read().decode(errors='replace')}")
    return json.loads(text) if text else {}
