#!/usr/bin/env sh
# Usage: ./build.sh        compile, self-check, simulated day
#        ./build.sh menu   compile, interactive console menu
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir out
find src -name '*.java' > out/sources.txt
javac --release 17 -encoding UTF-8 -d out @out/sources.txt
if [ "$1" = "menu" ]; then
    java -cp out com.ridehailing.app.ChennaiRideApp --menu
else
    java -cp out com.ridehailing.check.SelfCheck
    java -cp out com.ridehailing.app.ChennaiRideApp
fi
