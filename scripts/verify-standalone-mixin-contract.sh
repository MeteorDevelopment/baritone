#!/bin/sh
set -eu

if [ "$#" -ne 1 ]; then
    echo "Usage: $0 <standalone-jar>" >&2
    exit 2
fi

jar=$1
if [ ! -f "$jar" ]; then
    echo "Error: JAR not found: $jar" >&2
    exit 2
fi

if ! command -v javap >/dev/null 2>&1; then
    echo "Error: javap is required (install/use a JDK)" >&2
    exit 2
fi

inspect_class() {
    class=$1
    expected=$2
    output=$(javap -classpath "$jar" -p "$class" 2>&1) || {
        printf '%s\n' "$output" >&2
        echo "Error: unable to inspect $class in $jar" >&2
        return 1
    }

    if ! printf '%s\n' "$output" | grep -E "$expected" >/dev/null; then
        echo "Error: expected mixin contract not found in $class in $jar:" >&2
        echo "  $expected" >&2
        printf '%s\n' "$output" >&2
        return 1
    fi
}

inspect_class baritone.command.defaults.ComeCommand '^[[:space:]]*public void execute\(java\.lang\.String, .*ArgConsumer\);$'
inspect_class baritone.api.process.ICustomGoalProcess '^[[:space:]]*public default void setGoalAndPath\(baritone\.api\.pathing\.goals\.Goal\);$'
inspect_class baritone.api.BaritoneAPI '^[[:space:]]*public static baritone\.api\.Settings getSettings\(\);$'
inspect_class baritone.api.BaritoneAPI '^[[:space:]]*public static baritone\.api\.IBaritoneProvider getProvider\(\);$'
inspect_class baritone.api.IBaritoneProvider '^[[:space:]]*public abstract baritone\.api\.IBaritone getPrimaryBaritone\(\);$'
inspect_class baritone.api.IBaritone '^[[:space:]]*public abstract baritone\.api\.process\.ICustomGoalProcess getCustomGoalProcess\(\);$'
inspect_class baritone.api.IBaritone '^[[:space:]]*public abstract baritone\.api\.behavior\.IPathingBehavior getPathingBehavior\(\);$'

echo "Verified: ComeCommand.execute(String, IArgConsumer)"
echo "Verified: ICustomGoalProcess.setGoalAndPath(Goal)"
echo "Verified: BaritoneAPI and Meteor-used API method signatures"
