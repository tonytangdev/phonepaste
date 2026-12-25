"""Writes how Xcode has to sign and upload the iOS app, and installs the profiles for it.

    export_options.py ARCHIVE CERTIFICATE_SERIAL TEAM OPTIONS_PLIST

Left to choose by itself, Xcode takes a profile made for another certificate, or
asks for signing in Apple's cloud, which the role of our key does not allow.
"""

import base64
import plistlib
import sys
from pathlib import Path

from app_store_connect import ask, link

INSTALLED = Path.home() / "Library/Developer/Xcode/UserData/Provisioning Profiles"


def bundles_of(archive):
    app = next(Path(archive).glob("Products/Applications/*.app"))
    for bundle in [app, *app.glob("PlugIns/*.appex")]:
        yield plistlib.loads((bundle / "Info.plist").read_bytes())["CFBundleIdentifier"]


def certificate_with(serial):
    for certificate in ask("GET", "/v1/certificates", {"filter[certificateType]": "DISTRIBUTION"}):
        if certificate["attributes"]["serialNumber"].lstrip("0").upper() == serial.lstrip("0").upper():
            return certificate["id"]
    sys.exit("App Store Connect does not know the certificate in IOS_CERTIFICATE_BASE64. Was it revoked?")


def profile_for(bundle, serial):
    # Named after the certificate, so that a new one gets profiles of its own.
    name = f"{bundle} {serial[-8:]}"
    for profile in ask("GET", "/v1/profiles", {"filter[name]": name}):
        if profile["attributes"]["profileState"] == "ACTIVE":
            return profile["attributes"]
        ask("DELETE", f"/v1/profiles/{profile['id']}")
    found = ask("GET", "/v1/bundleIds", {"filter[identifier]": bundle})
    # The filter also finds longer names that start the same.
    identifier = next(one["id"] for one in found if one["attributes"]["identifier"] == bundle)
    created = {
        "type": "profiles",
        "attributes": {"name": name, "profileType": "IOS_APP_STORE"},
        "relationships": {
            "bundleId": link("bundleIds", identifier),
            "certificates": {"data": [link("certificates", certificate_with(serial))["data"]]},
        },
    }
    return ask("POST", "/v1/profiles", body=created)["attributes"]


def main():
    archive, serial, team, options = sys.argv[1:]
    INSTALLED.mkdir(parents=True, exist_ok=True)
    names = {}
    for bundle in bundles_of(archive):
        profile = profile_for(bundle, serial)
        content = base64.b64decode(profile["profileContent"])
        (INSTALLED / f"{profile['uuid']}.mobileprovision").write_bytes(content)
        names[bundle] = profile["name"]
    settings = {
        "method": "app-store-connect",
        "destination": "upload",
        "signingStyle": "manual",
        "signingCertificate": "Apple Distribution",
        "teamID": team,
        "provisioningProfiles": names,
        # Otherwise Xcode picks another build number than the one submitted afterwards.
        "manageAppVersionAndBuildNumber": False,
    }
    Path(options).write_bytes(plistlib.dumps(settings))


main()
