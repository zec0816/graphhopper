# CR: Add a departure time to route requests and return the estimated arrival time (ETA)

**Student:** Moaaz Khamis (22087790) · **Repository:** [zec0816/graphhopper](https://github.com/zec0816/graphhopper) · **Branch:** `assignment_moaazkhamis`

---

## A1. Describe and classify the CR

**Change Request:** A client calling `/route` can pass an optional `departure_time` (ISO-8601, e.g. `2026-12-11T08:00:00+08:00`). When it is given, the response contains `departure_time` and `arrival_time` for every path, and an `arrival_time` for every turn instruction (the clock time at which that instruction's segment is completed: departure time plus the sum of `time` of this and all earlier instructions). With `type=gpx`, the GPX `<time>` values start at the departure time instead of "now". Without the parameter, the response stays exactly as it is today.

**Issue link:** None. This is a self-written CR. Today a client only gets a duration (`"time": 129290` ms, `docs/web/api-doc.md` line 194) and has to work out clock times itself. GraphHopper already returns `departure_time`/`arrival_time`, but only for public transit (`pt.earliest_departure_time`, `api-doc.md` line 92), not for car, bike or foot routes.

**Classification: Perfective maintenance (ISO/IEC 14764).**
Routing already works correctly. The CR adds a new user-visible capability (clock-time ETAs) that improves an existing function. It does not fix a fault (corrective), does not react to a change in the environment such as a new Java version or OSM format (adaptive), and does not prevent a future fault (preventive).

---

## A2. Position impact analysis in the maintenance process

In **ISO/IEC 14764**, impact analysis is done in the **Problem and Modification Analysis** activity. In **IEEE 1219**, it is done in **Phase 2: Analysis**. It happens after the modification request has been received and classified, and before design and implementation.

**Inputs for my CR:**
- **Modification request:** this CR, *"departure time + ETA"*.
- **System baseline:** the fork `zec0816/graphhopper` at commit `0fbbee7`, with its git history.
- **Interface documentation:** the `/route` parameter table (`docs/web/api-doc.md` lines 32–52) and example JSON output (lines 100–197).
- **Existing related behaviour:** the GPX start time `gpx.millis` (`RouteResource.java` line 108) and the public-transit time fields.

**Decision it supports:** whether to approve the CR, and which implementation option to choose.
- **Size and risk:** 12 components to modify, 15 to retest, medium risk (B5).
- **Recommended option:** compute the ETA **once in `PathMerger`**, where instruction times are already final. Computing it in the serializers would repeat the logic for the JSON and the GPX output, and `MapMatchingResource` would not benefit.
- **Test strategy:** extend `RouteResourceTest`, `ResponsePathRepresentationTest` and `GpxConversionsTest`, and retest the level-1 and level-2 items in B3.

---

## A3. Define the impact sets

| Set | Definition | For this CR |
|---|---|---|
| **SIS**: Starting Impact Set | The components we first expect the CR to change, before any tool-based analysis. | `RouteResource`, `Parameters.Routing`, `Router` (`createPathMerger()`), `PathMerger.doWork()`, `ResponsePath`, `ResponsePathSerializer`, `docs/web/api-doc.md` (B1) |
| **CIS**: Candidate Impact Set | The SIS plus every component that the analysis tools say *might* be affected through call, data or configuration dependencies. | SIS + the 20 items in the B3 table (`GraphHopper.route()`, `MapMatchingResource`, `PtRouteResource`, `GpxConversions`, `ResponsePathDeserializerHelper`, `GraphHopperWeb`, the tests, …) |
| **AIS**: Actual Impact Set | The components that are actually changed once the CR is implemented. | Expected: the 7 SIS items + `ResponsePathDeserializerHelper` + `RouteResourceTest`, `ResponsePathRepresentationTest`, `GpxConversionsTest`, `RouteResourceClientHCTest` |
| **FPIS**: False Positive Impact Set | Components that were predicted to be affected but did not need to change: FPIS = (CIS ∪ DIS) \ AIS. | E.g. `InstructionListSerializer`, `Instruction`, `GHRequest`, `MapMatchingResource`, `MatchCommand`, `NavigateResponseConverter`, `maps/pt/*.js` (retest at most, no edit) |
| **DIS**: Discovered Impact Set | Components found to be affected during implementation that were not in the CIS. | Candidates (B4): the separate `graphhopper-maps` front-end repo, time-zone/DST handling of the offset, and custom `GHRequestTransformer` implementations outside the repo |

---

## A4. Traceability versus dependency analysis

**Traceability analysis** follows links *between different kinds of artifact*: from a requirement to the design, the code and the tests that realise it. It answers: "which documents, models and tests belong to this requirement?"

**Dependency analysis** follows links *inside the code*: one method calls another, a class reads a field another class writes, a file is wired through configuration. It uses call graphs, data-flow and dependency graphs to answer: "if this component changes, which other components can break?"

**Difference:** traceability works across artifact types (horizontal and vertical links between requirements, design, code and tests). Dependency analysis works within the source code.

**I mainly rely on dependency analysis.** GraphHopper has no requirements specification, design model or traceability matrix. The only related documentation is the `/route` parameter table in `docs/web/api-doc.md`, and nothing links a parameter there to the classes that implement it. The few traceability-like links that exist are naming conventions (`Parameters.Routing.*` constants and the JSON keys), and I followed them with text search (B2, technique 2). The code and its git history are the only reliable sources, so the analysis is a static call analysis, data-dependency search and co-change history (B2).

---

## B1. Identify the SIS

| # | Component (path) | What changes | How found |
|---|---|---|---|
| 1 | [`RouteResource.java`](https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/resources/RouteResource.java) | `doGet()` (line 84): new `@QueryParam("departure_time")` using the existing `OffsetDateTimeParam` class (already used by `PtRouteResource` line 65), so a bad format gives HTTP 400. `initHints()` (line 255, called at line 119) already copies every query parameter into the hints; the explicit parameter adds validation and documentation. `doPost()` (line 189) validates the same hint. `gpxSuccessResponseBuilder()` (line 243) uses the departure time as the GPX start time when it is present. | **Traced from the user interface:** the HTTP entry point for `/route` is the class annotated `@Path("route")`. Its parameter list already contains the related `gpx.millis` start time (line 108). |
| 2 | [`Parameters.java`](https://github.com/zec0816/graphhopper/blob/master/web-api/src/main/java/com/graphhopper/util/Parameters.java) | Add `Routing.DEPARTURE_TIME = "departure_time"` next to `INSTRUCTIONS` (line 105). | **Keyword search:** every routing hint key in `RouteResource` comes from `Parameters.Routing` (line 93). |
| 3 | [`Router.java`](https://github.com/zec0816/graphhopper/blob/master/core/src/main/java/com/graphhopper/routing/Router.java) | `createPathMerger()` (line 308): read the hint and pass it to `PathMerger`, as it already does for `INSTRUCTIONS` and `CALC_POINTS`. | **Reading the code:** `createPathMerger()` is where request hints become `PathMerger` settings. |
| 4 | [`PathMerger.java`](https://github.com/zec0816/graphhopper/blob/master/core/src/main/java/com/graphhopper/util/PathMerger.java) | New setter `setDepartureTime(Instant)`. At the end of `doWork()` (line 113; `setTime(fullTimeInMillis)` at line 204): path arrival = departure + `fullTimeInMillis`. Only if instructions are enabled, walk the `InstructionList`, add up `Instruction.getTime()`, and call `instruction.setExtraInfo("arrival_time", …)` (without instructions, `getInstructions()` throws, `ResponsePath` lines 248–249). | **Reading the code:** `doWork()` builds the `InstructionList` and sets the total time, so it is the first place where all times are final. |
| 5 | [`ResponsePath.java`](https://github.com/zec0816/graphhopper/blob/master/web-api/src/main/java/com/graphhopper/ResponsePath.java) | New nullable fields `departureTime` and `arrivalTime` with getters/setters, next to `time` (line 41). | **Reading the code:** it is the object that `doWork()` returns and the serializer reads. |
| 6 | [`ResponsePathSerializer.java`](https://github.com/zec0816/graphhopper/blob/master/web-api/src/main/java/com/graphhopper/jackson/ResponsePathSerializer.java) | `jsonObject()`: after `"time"` (line 97), write `departure_time` and `arrival_time`, **only when they are not null**. | **Keyword search** for `put("time"` (B2, technique 2). |
| 7 | [`docs/web/api-doc.md`](https://github.com/zec0816/graphhopper/blob/master/docs/web/api-doc.md) | Add `departure_time` to the parameter table (lines 32–52) and the new keys to the example output (line 100). | **Keyword search** for `departure_time` / `"time"` in `docs/` (hits `api-doc.md` lines 92 and 194). |

---

## B2. Dependency analysis with tools

### Technique 1: static analysis with the JDK 25 tools (`jdeps` and `javap`)

I compiled the fork with **OpenJDK 25.0.5.1** (the project targets `<release>25</release>`, `pom.xml` line 193): **655 source files → 981 class files, exit code 0**. Maven Central was not reachable from my analysis machine, so the third-party libraries were taken from the official GraphHopper 11.1 release jar (which bundles them), and every `com.graphhopper` class was compiled from the fork's own source. Three modules could not be compiled this way: `client-hc` (its OkHttp library is not inside the release jar), `tools` and `example`, plus the generated protobuf file `vector_tile/VectorTile.java` (38 of 693 main source files). Test sources were not compiled. Technique 2 covers these parts.

<table><tr><td align="center"><img src="./b2_jdk25_compile.png" width="850"><br><em>Figure B2.1: Compiling the fork with JDK 25</em></td></tr></table>

**(a) `jdeps`: class-level dependencies.** `jdeps -verbose:class -filter:none` lists, for every compiled class, the classes it references (`-filter:none` is needed, because by default jdeps hides dependencies between classes of the same package). Filtering for the central SIS classes and `NavigateResponseConverter` gives every compiled class that depends on them:

<table><tr><td align="center"><img src="./b2_jdeps_class_deps.png" width="800"><br><em>Figure B2.2: Classes that depend on <code>ResponsePath</code>, <code>ResponsePathSerializer</code>, <code>PathMerger</code> and <code>NavigateResponseConverter</code> (jdeps)</em></td></tr></table>

**(b) `javap`: call hierarchy from bytecode.** `javap -c -p` disassembles every class. My script `callers.sh` (in `docs/impact-analysis/22087790/tools/`) searches the disassembly for `invoke` instructions that target a given method, including method references such as `ResponsePath::getTime`, and prints the calling method. This works like an IDE's *Call Hierarchy*, but on the compiled code. The `Owner.method:` pattern stops prefix matches (`route` does not match `routeAlt`).

<table><tr><td align="center"><img src="./b2_javap_call_hierarchy.png" width="750"><br><em>Figure B2.3: Callers of the SIS methods (javap bytecode)</em></td></tr></table>

**What it shows:**
- `PathMerger.doWork()` has **4 callers**: `Router.routeAlt()`, `Router.concatenatePaths()`, **`MapMatchingResource.match()`** and the CLI **`MatchCommand.run()`**. The map-matching endpoint and the `match` command therefore run the changed method as well.
- `ResponsePathSerializer.jsonObject()` has **4 callers**: `RouteResource.doGet()`/`doPost()`, **`PtRouteResource.route()`** and `MapMatchingResource.match()`. A public-transit response passes through the changed serializer, so the new keys must not be written as `null` there.
- `Router.route()` is called by `GraphHopper.route()`, and `createPathMerger()` is called by `routeAlt()` and `concatenatePaths()`. All ways of routing (normal, alternative and round trip) reach the changed `PathMerger`.
- `jdeps` adds class-level dependents that are not direct calls: `GHResponse` holds `ResponsePath`s, `NavigateResponseConverter` uses both `ResponsePath` and `ResponsePathSerializer` and is used by `NavigateResource`, `ResponsePathDeserializerHelper` builds `ResponsePath` objects, and the public-transit routers (`PtRouterImpl`, `TripFromLabel`, …) create `ResponsePath`s too.
- **Limitations found:** `RouteResource.doGet()` shows **0 callers**, because Jersey calls it by reflection when an HTTP request arrives. With the default filter, jdeps hid same-package dependencies such as `GHResponse -> ResponsePath` and `NavigateResource -> NavigateResponseConverter`; they only appeared with `-filter:none`. Classes in `client-hc`, `tools` and `example` are not in the compiled set. Neither tool can see couplings through JSON key names or URL rewrites. Techniques 2 and 3 cover these gaps.

### Technique 2: text search for data and configuration dependencies (`grep`)

**(a) Which time parameters already exist?**

<table><tr><td align="center"><img src="./b2_grep_time_params.png" width="850"><br><em>Figure B2.4: Existing <code>departure_time</code> / <code>arrival_time</code> / <code>gpx.millis</code> usage</em></td></tr></table>

- The only existing start time for normal routes is `gpx.millis` (RouteResource.java:108), and it is used only for GPX.
- Public transit already uses `departure_time`/`arrival_time` as **leg-level** JSON keys, which the PT web page reads (`maps/pt/data/Leg.js` lines 48–49, `Path.js` lines 80–81). My new keys are **path-level** and must keep the same ISO-8601 format so that the two do not clash.
- Noise: 76 matches in `reader-gtfs` (in 8 files, e.g. `RealtimeFeed`, `GTFSFeed`) are uses of the GTFS `StopTime` fields and are unrelated. I filtered them out of the listing; their count (76) is shown on the last line of the screenshot.

**(b) Who writes and reads the JSON `"time"` key? (data dependency)**

<table><tr><td align="center"><img src="./b2_grep_json_time_key.png" width="850"><br><em>Figure B2.5: Writers and readers of the <code>"time"</code> key</em></td></tr></table>

- **Writers:** `ResponsePathSerializer` line 97 (path) and `InstructionListSerializer` line 44 (instruction). (`MapMatchingResource` line 184 writes an unrelated `"time"` in the match statistics.) The instruction serializer also copies every extra-info entry (`putAll`, line 47), so an `arrival_time` stored with `Instruction.setExtraInfo()` reaches the JSON **without changing that serializer**.
- **Reader:** `ResponsePathDeserializerHelper` lines 85 and 173 parse the JSON back into Java for the `client-hc` module. It is coupled to the serializer only through key names, which technique 1 cannot see.

### Technique 3: version history (`git log` co-change and `git blame`)

<table><tr><td align="center"><img src="./b2_git_cochange.png" width="850"><br><em>Figure B2.6: Files changed together with <code>RouteResource</code> and <code>PathMerger</code> since 2019</em></td></tr></table>

<table><tr><td align="center"><img src="./b2_git_blame.png" width="850"><br><em>Figure B2.7: History of the GPX start-time code</em></td></tr></table>

- `RouteResource` changes together with `RouteResourceTest` (11 times), `GHRequest` (11), `GraphHopperWeb` (10) and `MapMatchingResource` (13). These co-change partners support putting the client and the map-matching resource into the CIS.
- `PathMerger` changes most often with `PathSimplificationTest` (16), `InstructionsFromEdges` (9), `InstructionListTest` (8) and `Router` (8). Instruction tests are therefore likely to need a re-run.
- `git blame` shows that the `gpx.millis` code dates from 2018. `git log -S` shows that GPX was removed from POST in commit `c38bf20` (#2006), so the GPX part of the CR only applies to GET.

### Technique 4: AI coding assistant (used as allowed in the brief)

**Prompt used:**
> "In the GraphHopper repo, I want to add an optional `departure_time` parameter to `/route` and return `arrival_time` for the path and for each instruction. Given that `PathMerger.doWork()`, `ResponsePathSerializer.jsonObject()` and `RouteResource` are the starting impact set, list other classes that could be affected, the dependency type, and anything static analysis would miss."

**Answer (excerpt):**
> 1. `PtRedirectFilter`: `/route` requests with `profile=pt` are rewritten to `/route-pt`, so `departure_time` would hit the PT endpoint instead. *Configuration dependency.*
> 2. The PT web page (`maps/pt/data/*.js`) already reads `departure_time`/`arrival_time` from PT legs; keep the same name and format to avoid confusion. *Data dependency by key name.*
> 3. `NavigateResource` / `NavigateResponseConverter` build their own route response from `ResponsePath`; `/navigate` would need its own `departure_time` parameter. *Call dependency.*
> 4. Static analysis will miss reflection (Jersey, Jackson `@JsonAnySetter`) and anything that only shares JSON key names, such as client code that parses the response.

**How I checked it:** I checked every suggestion against the code with techniques 1–3 before accepting it. Items that came from the AI are marked **(AI)** in the B3 table. Points 1, 2 and 4 were confirmed (Fig. B2.4, B2.5 and the doGet result in Fig. B2.3). Point 3 was only partly right and its conclusion was rejected: `/navigate` GET builds its own request (`NavigateResource` line 121) and `NavigateResponseConverter` never outputs the new fields (a POST hint would reach `PathMerger` via line 165 but is not serialized), so exposing an ETA in `/navigate` would be a separate CR. `NavigateResource` stays in the CIS as retest only.

### Call graph of the change

<table><tr><td align="center"><img src="./b2_call_graph.png" width="750"><br><em>Figure B2.8: Call graph of GET/POST <code>/route</code> after the CR (green = modified / new, white = unchanged)</em></td></tr></table>

---

## B3. Build the CIS with ripple levels

| # | Component | Dependency type | Ripple level | How found | Action |
|---|---|---|---|---|---|
| 1 | `GraphHopper.route()` (core) | call `Router.route()` via `createRouter().route(request)` (line 1465) | 1 | Technique 1b (javap) | Retest |
| 2 | `GHRequest` (web-api) | data: POST body → hints via `@JsonAnySetter` (line 188) | 1 | Reading the code | Retest (no edit) |
| 3 | `MapMatchingResource` (web-bundle) | call `doWork()` (162), `jsonObject()` (179) | 1 | Technique 1b (javap), 1a (jdeps) | Retest |
| 4 | `MatchCommand` (web, CLI) | call `new PathMerger()…doWork()` (132–134), `createGPX()` (144) | 1 | Technique 1b (javap) | Retest |
| 5 | `Instruction` / `InstructionList` (web-api) | data: holds `extraInfo["arrival_time"]` | 1 | Reading `PathMerger` + technique 2b (`putAll`) | Retest (no edit) |
| 6 | `InstructionListSerializer` (web-api) | data: `putAll(extraInfo)` line 47 | 1 | Technique 2b | Retest (no edit) |
| 7 | `GpxConversions.createGPX()` (web-bundle) | call/data: `startTimeMillis` | 1 | Technique 1b (javap) + 3 (git blame) | Retest |
| 8 | `PtRouteResource` (web-bundle) | call `jsonObject()` (line 100) | 1 | Technique 1b (javap) | Retest: must not emit `null` keys |
| 9 | `NavigateResponseConverter` (navigation) | call `ResponsePath.getTime()` (183), uses `ResponsePathSerializer` | 1 | Technique 1a (jdeps) | Retest |
| 10 | `ResponsePathDeserializerHelper` (web-api) | data: parses the JSON keys (lines 85, 173) | 1 | Technique 2b | **Modify**: read the new keys |
| 11 | `PtRedirectFilter` (web-bundle) | configuration: rewrites `/route` → `/route-pt` when `profile=pt` (line 32) | 1 | Technique 4 **(AI)**, confirmed with technique 2 (`grep route-pt`, Fig. B2.5) | Retest |
| 12 | `RouteResourceTest` (web) | test of `RouteResource` | 1 | Technique 3 (co-change 11×) | **Modify**: add tests |
| 13 | `ResponsePathRepresentationTest` (web-api) | test of the serializer | 1 | Technique 2 (`grep ResponsePathSerializer` in `src/test`) | **Modify**: add test |
| 14 | `GpxConversionsTest` (web-bundle) | test of GPX times | 1 | Technique 2 (search `src/test` for `GpxConversions`) | **Modify**: add test |
| 15 | `InstructionListTest`, `PathSimplificationTest` (core) | test of `PathMerger` output | 1 | Technique 3 (co-change 8× / 16×) | Retest |
| 16 | `GraphHopperWeb` (client-hc) | call `createResponsePath()` (line 204); forwards hints (lines 289, 373) | 2 | Technique 2b (data link from row 10) + technique 3 (co-changes 10× with `RouteResource`) | Retest |
| 17 | `NavigateResource` (navigation) | call `NavigateResponseConverter` (lines 148, 156) | 2 | Technique 4 **(AI)**, confirmed with jdeps `-filter:none` (Fig. B2.2) | Retest |
| 18 | `maps/pt/data/*.js` (web-bundle) | data: same key name `arrival_time` (Leg.js 48–49) | 2 | Technique 4 **(AI)**, confirmed with technique 2a (Fig. B2.4) | Retest |
| 19 | `RouteResourceClientHCTest` (web) | test of `GraphHopperWeb` | 2 | Technique 2 (search `src/test` for `GraphHopperWeb`) | **Modify**: assert the new field |
| 20 | `GpxTravelTimeConsistencyTest` (web) | test: GPX times vs instruction times | 2 | Technique 2 (`find`) | Retest |

Counting is per row (rows 5, 15 and 18 group closely related classes or files). Other tests that exercise these classes (`NavigateResponseConverterTest`, `GraphHopperWebTest`, `MapMatchingTest`) run as part of the same module test suites and are covered by the retest of rows 9, 16 and 3.

<table><tr><td align="center"><img src="./b3_ripple_graph.png" width="900"><br><em>Figure B3.1: Ripple effect from the SIS outward (red = modify, orange = retest level 1, blue = retest level 2)</em></td></tr></table>

---

## B4. Check your estimate

### Hand trace: SIS → level 1 → level 2

`ResponsePathSerializer.jsonObject()` **(SIS)** writes `paths[i].time` at line 97, and after the CR it also writes `arrival_time` there.
→ **Level 1:** `ResponsePathDeserializerHelper.createResponsePath()` reads the same JSON object. Line 173 calls `path.get("time").asLong()` and copies the value into a new `ResponsePath` with `setTime()`. There is no Java call between the two classes, only the shared key name. Without a matching change, a Java client would silently drop the new `arrival_time`.
→ **Level 2:** `GraphHopperWeb.route()` (client-hc, line 204) calls `ResponsePathDeserializerHelper.createResponsePath(objectMapper, path, …)` for every path in the HTTP response. Every Java program that uses the official client therefore depends on this chain. The request side also works without a change: `GraphHopperWeb` copies all hints into the POST body (line 289) and the GET URL (line 373), so `departure_time` reaches the server automatically.
**Conclusion:** the trace confirms rows 10 and 16 of the CIS. Level 1 must be modified, and level 2 only needs a retest plus one assertion in `RouteResourceClientHCTest`.

### A likely false positive in the CIS

**`MapMatchingResource`** (row 3). Technique 1 shows that it calls `PathMerger.doWork()` and `ResponsePathSerializer.jsonObject()`, so it looks impacted. When I read the code, it builds its own `PathMerger` (line 156, used at line 162) and **never calls `setDepartureTime()`**. The departure time therefore stays `null`, the ETA loop is skipped, and the serializer writes no new keys. The `/match` output is unchanged, so this component belongs in the FPIS: retest once, no edit. `MatchCommand` and `InstructionListSerializer` are similar false positives.

### An item that could be missing (possible DIS)

1. **The GraphHopper Maps front end** is a separate repository (`graphhopper/graphhopper-maps`) that the web bundle downloads at build time. To *show* the ETA in the map UI, that repo needs a change too. It is invisible to every tool here because it is not in this repository.
2. **Reflection and configuration:** Jersey binds `@QueryParam("departure_time")` by reflection, and Jackson puts the POST field into the hints through `@JsonAnySetter` (GHRequest line 188). A custom `GHRequestTransformer` deployed outside the repo could change or drop the hint without any static link.
3. **Time-zone format:** the PT dates are written by Jackson's `StdDateFormat` in UTC (`GraphHopperBundle` line 232). If the new fields should keep the caller's offset instead, the formatting needs a decision (`Instant` vs `OffsetDateTime`). In an unencoded GET URL, the `+` in `+08:00` is also decoded as a space, so clients must send `%2B08:00` (`GraphHopperWeb` already encodes it, line 373+). No tool flags this, because it is a requirement and URL-encoding question rather than a code dependency.

---

## B5. Effort, risk and tool reflection

**Size of the change:**
- **Modify:** 7 SIS components + 1 deserializer + 4 test classes = **12 components** (about 120–180 lines including tests).
- **Retest:** **15 components** across 6 Maven modules (`web-api`, `core`, `web-bundle`, `web`, `client-hc`, `navigation`).
- **Estimated effort:** about 2 person-days (1 day to implement and test, 0.5 day for the client and docs, 0.5 day for review and regression runs).

**Risk: Medium.**
- The change is **additive and opt-in**. Without `departure_time`, the code path is skipped, so existing responses stay byte-for-byte the same (the serializer writes the new keys only when they are not null).
- It still crosses **6 modules** and changes the **public JSON API** that external clients parse. `ResponsePathSerializer` is shared with public transit and map matching, and two other CRs in our group (Amna's waypoint limit, which also edits `Router`, and Farisya's isochrone response) work in nearby code. Merge conflicts in `Router.java` are likely.
- Parsing user-supplied dates adds a validation risk: a bad format must return HTTP 400, not a 500.

| Tool | Strength | Limitation |
|---|---|---|
| `jdeps` (JDK 25) | Complete class-level dependency list of all 981 compiled classes, straight from the bytecode, so nothing is missed through naming | Only class level, not method level; hides same-package dependencies unless `-filter:none` is used; needs the code to compile (here `client-hc`, `tools`, `example` were missing) |
| `javap` + `callers.sh` (JDK 25) | Exact method-level call sites, including chained calls such as `createRouter().route()`, `new PathMerger(…).doWork()` and method references (`ResponsePath::getTime`) | Blind to reflection (Jersey calls `doGet()`, shown with 0 callers) and to coupling through JSON keys or configuration |
| `grep` text search | Finds data and configuration coupling that has no Java call: JSON keys, URL rewrites, JavaScript readers | Noisy. 76 GTFS matches were irrelevant, and a hit does not prove a real dependency |
| `git log` co-change / `git blame` | Shows which files historically change together (e.g. `RouteResourceTest` 11×) and why the code is the way it is | Only reflects past changes. A brand-new coupling, such as the new JSON keys, has no history yet; without `--follow`, files that were moved (e.g. the old `api/` module) are counted under their old paths |
| AI coding assistant | Quickly suggested non-obvious items (`PtRedirectFilter`, the PT JS key clash, `NavigateResource`) | Can be confidently wrong (its `/navigate` conclusion was rejected). Every item had to be checked against the code |
