#!/usr/bin/env bash
# Offline verification of the pure-Kotlin packages (core.model, core.domain, engine) WITHOUT Maven/Google repositories.
# Uses the Kotlin compiler, kotlin-stdlib and JUnit bundled inside a local Gradle 8.x distribution.
# The kotlinx.serialization compiler plugin is not available offline, so JSON round-trip tests are skipped here
# (they run in the normal Gradle build: ./gradlew :app:testDebugUnitTest).
# Usage: GRADLE_HOME=/opt/gradle-8.14.3 tools/offline_engine_check.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
L="${GRADLE_HOME:-/opt/gradle-8.14.3}/lib"
KV=$(ls "$L" | sed -n 's/^kotlin-compiler-embeddable-\(.*\)\.jar$/\1/p' | head -1)
CPC="$L/kotlin-compiler-embeddable-$KV.jar:$L/kotlin-stdlib-$KV.jar:$L/kotlin-script-runtime-$KV.jar:$L/kotlin-reflect-$KV.jar:$L/kotlin-daemon-embeddable-$KV.jar:$(ls $L/trove4j-*.jar):$(ls $L/kotlinx-coroutines-core-jvm-*.jar):$(ls $L/annotations-*.jar | head -1)"
LIBS="$L/kotlin-stdlib-$KV.jar:$(ls $L/kotlinx-coroutines-core-jvm-*.jar):$(ls $L/javax.inject-*.jar):$(ls $L/kotlinx-serialization-core-jvm-*.jar):$(ls $L/kotlinx-serialization-json-jvm-*.jar):$(ls $L/junit-4*.jar):$(ls $L/hamcrest-core-*.jar)"
WORK=$(mktemp -d)
mkdir -p "$WORK/src" "$WORK/out"
python3 - "$ROOT" "$WORK" <<'PY'
import json, re, sys
root, work = sys.argv[1], sys.argv[2]
c = json.load(open(f"{root}/app/src/main/assets/catalog/cards.json"))
L = ["package com.arpk.cwacg.engine", "import com.arpk.cwacg.core.model.*", "object HarnessCatalog { val catalog = Catalog(listOf("]
for x in c:
    if x["type"] == "agent": L.append(f'AgentCard("{x["id"]}","{x["name"]}",Side.{x["side"]},{x["initiative"]}),')
    elif x["type"] == "group": L.append(f'GroupCard("{x["id"]}","{x["name"]}",Category.{x["category"].upper()},{x["influence"]}),')
    else:
        bias = ",".join("Category.fromCode('" + ("\\$" if ch == "$" else ch) + "')" for ch in x["bias"])
        ev = f'EventKind.fromCardId("{x["id"]}")' if x["type"] == "event" else "null"
        L.append(f'ObjectiveCard("{x["id"]}","{x["name"]}",{x["stability"]},{x["population"]},{x["vp"]},listOf({bias}),{ev}),')
L.append(")) }")
open(f"{work}/src/HarnessCatalog.kt", "w").write("\n".join(L))
import glob, shutil
for f in glob.glob(f"{root}/app/src/test/kotlin/com/arpk/cwacg/engine/*.kt"):
    s = open(f).read()
    if f.endswith("TestSupport.kt"):
        s = re.sub(r"val catalog: Catalog by lazy \{.*?\n    \}", "val catalog: Catalog by lazy { HarnessCatalog.catalog }", s, flags=re.S)
        s = s.replace("import com.arpk.cwacg.core.model.CatalogJson\n", "").replace("import java.io.File\n", "")
    if f.endswith("PropertyTest.kt"):
        s = re.sub(r"    @Test\n    fun stateSurvivesJsonRoundTripAtEveryDecision.*?\n    }\n\n    @Test\n    fun actionsSurviveJsonRoundTrip.*?\n    }\n", "", s, flags=re.S)
        s = s.replace("private val json = Json { encodeDefaults = true }", "")
        s = re.sub(r'\n\s*// the serialised view contains no deck order\n.*?\n.*?\n', "\n", s)
    open(f"{work}/src/" + f.split("/")[-1], "w").write(s)
PY
java -Xmx3g -cp "$CPC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$LIBS" -d "$WORK/out" -jvm-target 17 \
  $(find "$ROOT/app/src/main/kotlin/com/arpk/cwacg/core/model" "$ROOT/app/src/main/kotlin/com/arpk/cwacg/core/domain" "$ROOT/app/src/main/kotlin/com/arpk/cwacg/engine" -name "*.kt") \
  "$ROOT/app/src/test/kotlin/com/arpk/cwacg/core/domain/StatisticsTest.kt" "$WORK"/src/*.kt 2>&1 | grep -v "^warning" || true
java -Xmx3g -cp "$WORK/out:$LIBS" org.junit.runner.JUnitCore \
  com.arpk.cwacg.engine.EdgeCaseTest com.arpk.cwacg.engine.FlowTest com.arpk.cwacg.engine.GroupPowersTest \
  com.arpk.cwacg.engine.CeaseFireTest com.arpk.cwacg.engine.AgentTest com.arpk.cwacg.engine.EventTest \
  com.arpk.cwacg.engine.PropertyTest com.arpk.cwacg.engine.AiTest com.arpk.cwacg.core.domain.StatisticsTest
