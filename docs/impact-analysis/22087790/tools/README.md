# Tools used for the impact analysis (22087790)

- `callers.sh`: bytecode "call hierarchy". It prints every method whose compiled code calls `<Owner>.<method>`, directly or as a method reference, using the JDK's `javap`. See its header for usage and limits.
- `sources.txt`: the 655 main source files that were compiled (paths relative to the repository root).
- `b2_callgraph.dot`, `b3_ripple.dot`: Graphviz sources of the two graphs (`dot -Tpng <file>.dot -o <file>.png`).

## Reproduction (OpenJDK 25)

1. **Build.** With Maven: `mvn -q clean install -DskipTests`, then merge the module outputs: `mkdir classes && for d in */target/classes; do cp -r "$d"/. classes/; done`.
   For this report I used an offline alternative: `javac --release 25 -proc:none -encoding UTF-8 -cp <jars> -d classes @sources.txt`, where `<jars>` is the official `graphhopper-web-11.1.jar` (it bundles the third-party libraries, because Maven Central was not reachable). I also added a copy of that jar's `org.openstreetmap.osmosis.osmbinary` protobuf classes, relocated to the package name `crosby.binary` that the fork expects. `client-hc`, `tools`, `example` and `vector_tile/VectorTile.java` were not compiled.
2. `find classes -name '*.class' | sed 's|^classes/||;s|\.class$||;s|/|.|g' > classlist.txt`
3. Callers: `./callers.sh com/graphhopper/util/PathMerger doWork` (run in the folder that holds `classes/` and `classlist.txt`).
4. Class dependencies: `jdeps -verbose:class -filter:none -cp <jars> classes | grep -- '-> com.graphhopper.ResponsePath '`

`classes/` and `classlist.txt` are build outputs and are not committed. The screenshots were taken of a real xterm terminal running these commands. The prompt text `ia@graphhopper` was set by the screenshot script.
