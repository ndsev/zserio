#!/usr/bin/env bash

# Decides whether a CI run is a full run, the smoke run or the quick check, see select_legs.yml.
#
# Usage: select_run.sh <event name> <ref name> <full input> <quick input>
#
# Prints "full=true|false" and "quick=true|false", at most one of them is true. Both false is the smoke run.

main()
{
    local EVENT_NAME="$1"; shift
    local REF_NAME="$1"; shift
    local FULL_INPUT="$1"; shift
    local QUICK_INPUT="$1"; shift

    local FULL=false
    local QUICK=false
    if [[ "${FULL_INPUT}" == "true" ]] ; then
        FULL=true
    elif [[ "${QUICK_INPUT}" == "true" ]] ; then
        # a manual run or a calling workflow asks for it, other events leave the input empty
        QUICK=true
    elif [[ "${EVENT_NAME}" == "workflow_dispatch" ]] ; then
        FULL=true
    elif [[ "${EVENT_NAME}" == "push" && ( "${REF_NAME}" == "master" || "${REF_NAME}" == release/* ) ]] ; then
        FULL=true
    fi

    echo "full=${FULL}"
    echo "quick=${QUICK}"
}

main "$@"
