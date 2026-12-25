"""Submits an uploaded build to the App Store.

    app_store.py uploaded VERSION BUILD                  # prints yes or no
    app_store.py submit VERSION BUILD WHATS_NEW_FILE
"""

import os
import sys
import time
from pathlib import Path

from app_store_connect import ask, link

BUNDLE = "io.github.tonytangdev.phonepaste"
POLL_SECONDS = float(os.environ.get("APP_STORE_POLL_SECONDS", "30"))
PROCESSING_SECONDS = 45 * 60

# A version that the store still lets us change, so that the next one takes its place.
OPEN = "PREPARE_FOR_SUBMISSION,DEVELOPER_REJECTED,REJECTED,METADATA_REJECTED,INVALID_BINARY"
SUBMITTED = ("WAITING_FOR_REVIEW", "IN_REVIEW", "ACCEPTED", "PENDING_APPLE_RELEASE")
RELEASED = ("PENDING_DEVELOPER_RELEASE", "PROCESSING_FOR_DISTRIBUTION", "READY_FOR_DISTRIBUTION")


def find_build(app, version, number):
    found = ask(
        "GET",
        "/v1/builds",
        {"filter[app]": app, "filter[preReleaseVersion.version]": version, "filter[version]": number},
    )
    return found[0] if found else None


def processed_build(app, version, number):
    deadline = time.monotonic() + PROCESSING_SECONDS
    while time.monotonic() < deadline:
        build = find_build(app, version, number)
        state = build["attributes"]["processingState"] if build else "PROCESSING"
        if state == "VALID":
            return build["id"]
        if state != "PROCESSING":
            sys.exit(f"Apple could not process build {number}: {state}. It sent an email that says why.")
        time.sleep(POLL_SECONDS)
    sys.exit("Apple is still processing the build. Run this job again later: it does not upload twice.")


def version_to_submit(app, version):
    """The store's page for this version, and whether it can still change. No page when it was submitted before."""
    versions = f"/v1/apps/{app}/appStoreVersions"
    same = ask("GET", versions, {"filter[platform]": "IOS", "filter[versionString]": version})
    state = same[0]["attributes"]["appVersionState"] if same else None
    if state in SUBMITTED + RELEASED:
        return None, False
    # A run that stopped just before the end left it complete, and locked.
    if state == "READY_FOR_REVIEW":
        return same[0]["id"], False
    attributes = {"versionString": version, "releaseType": "AFTER_APPROVAL"}
    open_ones = ask("GET", versions, {"filter[platform]": "IOS", "filter[appVersionState]": OPEN})
    if open_ones:
        page = open_ones[0]["id"]
        ask(
            "PATCH",
            f"/v1/appStoreVersions/{page}",
            body={"type": "appStoreVersions", "id": page, "attributes": attributes},
        )
        return page, True
    created = {
        "type": "appStoreVersions",
        "attributes": {"platform": "IOS", **attributes},
        "relationships": {"app": link("apps", app)},
    }
    return ask("POST", "/v1/appStoreVersions", body=created)["id"], True


def write_whats_new(page, text):
    for language in ask("GET", f"/v1/appStoreVersions/{page}/appStoreVersionLocalizations"):
        kind, identifier = language["type"], language["id"]
        ask(
            "PATCH",
            f"/v1/{kind}/{identifier}",
            body={"type": kind, "id": identifier, "attributes": {"whatsNew": text}},
        )


def send_to_review(app, page):
    # A run that stopped before the last step leaves a submission to carry on with.
    waiting = {"filter[app]": app, "filter[platform]": "IOS", "filter[state]": "READY_FOR_REVIEW"}
    unfinished = ask("GET", "/v1/reviewSubmissions", waiting)
    submission = unfinished[0] if unfinished else ask(
        "POST",
        "/v1/reviewSubmissions",
        body={
            "type": "reviewSubmissions",
            "attributes": {"platform": "IOS"},
            "relationships": {"app": link("apps", app)},
        },
    )
    identifier = submission["id"]
    if not ask("GET", f"/v1/reviewSubmissions/{identifier}/items"):
        relationships = {
            "reviewSubmission": link("reviewSubmissions", identifier),
            "appStoreVersion": link("appStoreVersions", page),
        }
        ask(
            "POST",
            "/v1/reviewSubmissionItems",
            body={"type": "reviewSubmissionItems", "relationships": relationships},
        )
    ask(
        "PATCH",
        f"/v1/reviewSubmissions/{identifier}",
        body={"type": "reviewSubmissions", "id": identifier, "attributes": {"submitted": True}},
    )


def main():
    command, version, number, *rest = sys.argv[1:]
    app = ask("GET", "/v1/apps", {"filter[bundleId]": BUNDLE})[0]["id"]
    if command == "uploaded":
        print("yes" if find_build(app, version, number) else "no")
        return

    build = processed_build(app, version, number)
    page, can_change = version_to_submit(app, version)
    if page is None:
        print(f"{version} was already submitted.")
        return
    if can_change:
        ask("PATCH", f"/v1/appStoreVersions/{page}/relationships/build", body=link("builds", build)["data"])
        write_whats_new(page, Path(rest[0]).read_text().strip())
    send_to_review(app, page)
    print(f"{version} ({number}) is waiting for Apple's review, and comes out once it passes.")


main()
