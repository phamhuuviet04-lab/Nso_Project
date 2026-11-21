#!/bin/sh
# Chạy server NSO cho Termux / VPS Linux yếu (1-2 nhân, 1-2 GB RAM).
RAM_MAX=${RAM_MAX:-512m}
cd "$(dirname "$0")"
export NSO_RESTART_LOOP=1
while :; do
    java -server -XX:-OmitStackTraceInFastThrow -Dfile.encoding=UTF-8 -Dninja.headless=true -Xms64m -Xmx$RAM_MAX -XX:+UseG1GC -XX:G1PeriodicGCInterval=20000 -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=25 -XX:+UseStringDeduplication -XX:MaxMetaspaceSize=128m -XX:ReservedCodeCacheSize=48m -XX:CICompilerCount=2 -Xss384k -XX:MaxDirectMemorySize=64m -XX:+ExitOnOutOfMemoryError -jar Nso.jar
    [ $? -eq 3 ] || break
    echo "Bảo trì xong. Server tự khởi động lại sau 5 phút nữa..."
    sleep 300
done
