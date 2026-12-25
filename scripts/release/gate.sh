#!/bin/sh
# Waits until CI has passed on main for the commit a release is made from, so
# that a release need not run it again: machines with a Mac are scarce.
#
#     gate.sh COMMIT    # in a workflow, with GH_TOKEN and GH_REPO
set -eu

commit=$1
wait=${GATE_WAIT_SECONDS:-30}
# A tag pushed together with main can be here before GitHub lists the run.
patience=10

while :; do
    run=$(gh api "repos/$GH_REPO/actions/workflows/ci.yml/runs?branch=main&event=push&head_sha=$commit" \
        --jq '.workflow_runs[0] // empty | "\(.status) \(.conclusion) \(.html_url)"')
    case "$run" in
        "completed success "*)
            echo "CI passed: ${run##* }"
            exit 0
            ;;
        "completed "*)
            echo "::error::CI did not pass on this commit. Run its failed jobs again, then this one: ${run##* }"
            exit 1
            ;;
        "")
            patience=$((patience - 1))
            if [ "$patience" -eq 0 ]; then
                echo "::error::CI never ran on main for this commit. Tag a commit that was pushed to main."
                exit 1
            fi
            ;;
        *) echo "CI is still running: ${run##* }" ;;
    esac
    sleep "$wait"
done
