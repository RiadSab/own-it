#!/usr/bin/env bash
# Installs the simulator build of the iOS app on an iPhone and an iPad simulator, opens it in light and dark mode,
# and saves a screenshot of each. Fails when the app is not running a few seconds after launch.
#
# Usage: ios-simulator-screenshots.sh <path to the .app> <output folder>
set -euo pipefail

app="$1"
out="$2"
bundle_id="dev.sabti.againandagain"
runtime="iOS-26-4"
devices=("iPhone 17" "iPad Air 11-inch (M4)")
startup_seconds=15

mkdir -p "$out"

udid_of() {
    xcrun simctl list devices available --json |
        jq -r --arg runtime "$runtime" --arg name "$1" \
            '[.devices | to_entries[] | select(.key | endswith($runtime)) | .value[] | select(.name == $name)][0].udid // empty'
}

is_running() {
    # grep reads the whole list: with -q it could stop early, and pipefail would then report the closed pipe.
    xcrun simctl spawn "$1" launchctl list | grep "UIKitApplication:$bundle_id" >/dev/null
}

save_crash_reports() {
    find "$HOME/Library/Logs/DiagnosticReports" -name 'again-and-again*' -exec cp {} "$out" \; 2>/dev/null || true
}

for name in "${devices[@]}"; do
    udid="$(udid_of "$name")"
    if [ -z "$udid" ]; then
        echo "No available simulator named '$name' for $runtime. Available devices:" >&2
        xcrun simctl list devices available >&2
        exit 1
    fi
    file_name="$(echo "$name" | tr -cs '[:alnum:]' '-' | tr '[:upper:]' '[:lower:]' | sed 's/-$//')"

    echo "Booting $name ($udid)"
    xcrun simctl bootstatus "$udid" -b
    xcrun simctl install "$udid" "$app"

    for appearance in light dark; do
        xcrun simctl ui "$udid" appearance "$appearance"
        xcrun simctl launch "$udid" "$bundle_id"
        sleep "$startup_seconds"
        if ! is_running "$udid"; then
            echo "The app was not running $startup_seconds seconds after launch on $name ($appearance)." >&2
            save_crash_reports
            exit 1
        fi
        xcrun simctl io "$udid" screenshot "$out/$file_name-$appearance.png"
        xcrun simctl terminate "$udid" "$bundle_id"
    done

    xcrun simctl shutdown "$udid"
done

echo "Screenshots saved in $out"
