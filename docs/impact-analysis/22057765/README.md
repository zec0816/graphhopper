# CR: Low-emission zone as `/route` path detail (#3057)

## A1. Describe and classify the CR

**Change Request:** When a client calls `/route` with `details=low_emission_zone`, each successful response includes `paths[].details.low_emission_zone` as intervals `[from_index, to_index, value]` indicating which parts of the route lie inside a low-emission (clean-air) zone. Routing, access rules, and instructions are **unchanged**—this is **information only** (no blocking in this CR).

**Issue Link:** https://github.com/graphhopper/graphhopper/issues/3057

**Classification: Perfective maintenance (ISO/IEC 14764).**  
The routing engine works correctly today; the CR adds optional metadata for integrators and map UIs. It does not fix a defect (not corrective), is not mainly about preventing future faults (not preventive), and is only secondarily adaptive (reflecting real-world LEZ data from OSM/custom areas).

---

## A2. Position impact analysis in the maintenance process

According to **ISO/IEC 14764**, impact analysis is conducted in **Phase 2: Problem and Modification Analysis**. In **IEEE 1219**, it is conducted in **Phase 2: Analysis**.

**Input for my CR:**
- **Modification request:** GitHub issue #3057 and the scoped CR above (path detail only; no access blocking).
- **System baseline:** Fork `https://github.com/zec0816/graphhopper` at the branch baseline commit, including git history.
- **Functional / interface requirements:** `docs/web/api-doc.md` — `details` query parameter (documents `road_class`, `average_speed`, etc.); example JSON with `paths[].details` (~line 191).
- **Configuration status:** `config-example.yml` — `graph.encoded_values`; optional `custom_areas.directory` per `docs/core/custom-areas-and-country-rules.md`.

**Decision it supports:**
- **Impact analysis:** Moderate scope—new import-time encoded value plus existing path-details pipeline; no algorithm redesign (B5).
- **Approved modification:** CR can be approved if scoped (ways + custom areas first; OSM relations as follow-up).
- **Recommended option:** Register `low_emission_zone` in `DefaultImportRegistry` with a TagParser; rely on `PathDetailsBuilderFactory` for `details=low_emission_zone` once the value is on edges (same pattern as `road_class`).
- **Test strategy:** Extend `RouteResourceTest` (model: `testPathDetailsRoadClass`); test graph with LEZ-tagged ways or custom area; retest `RouteResource`, `MapMatchingResource` with `details` unchanged.

---

## A3. Define the impact sets

| Set | Definition | For this CR |
|---|---|---|
| **SIS** | Components we first assume the CR will change, before deeper analysis. | New LEZ encoded value + TagParser; `DefaultImportRegistry.java`; `config-example.yml`; `docs/web/api-doc.md` |
| **CIS** | SIS plus components analysis tools predict might be affected. | SIS + items in the B3 table (`PathDetailsBuilderFactory`, `PathMerger`, `PathDetailsFromEdges`, `RouteResource`, tests, `MapMatchingResource`, `OSMReader`/custom areas, `InfoResource`) |
| **AIS** | Components actually changed after the CR is implemented. | Expected: SIS + `RouteResourceTest` (+ import fixture); `PathDetailsBuilderFactory` / `RouteResource` often **retest only** |
| **FPIS** | Predicted affected but not changed: (CIS ∪ DIS) \ AIS. | `InstructionsFromEdges`, `NavigateResource`, isochrone map UI, CH/LM cores; teammates’ CRs (errors, ETA, copyrights, waypoint limits) |
| **DIS** | Affected during work but not in initial CIS. | Mandatory **graph reimport**; OSM **relations** for LEZ (#3057); production `custom_areas.directory` GeoJSON; external API clients; `POST /route` `details` body |

---

## A4. Traceability versus dependency analysis

**Traceability analysis** follows links between software artifacts (requirements, design, code, tests)—horizontally across models or vertically within one model.

**Dependency analysis** follows syntactic and data dependencies in code (method calls, encoded values on edges, JSON keys).

**Difference:** Traceability links *documents and models*; dependency analysis links *code and data flow*.

I mainly rely on **dependency analysis.** GraphHopper has no traceability matrix from issue #3057 to Java classes. `api-doc.md` describes `details=` but does not name `low_emission_zone`. The reliable chain is: HTTP `/route` → `RouteResource` → `PathMerger` → `PathDetailsFromEdges` → `PathDetailsBuilderFactory` → edge encoded values ← import (`DefaultImportRegistry`, parsers). I use Find Usages, Call Hierarchy, text search, and git history (B2) to populate the CIS.

---

## B1. Identify the SIS

| # | Component (path) | What changes | How found |
|---|---|---|---|
| 1 | [`DefaultImportRegistry.java`](https://github.com/zec0816/graphhopper/blob/master/core/src/main/java/com/graphhopper/routing/ev/DefaultImportRegistry.java) | Register import unit for `low_emission_zone` (pattern: `RoadClass.KEY` + `OSMRoadClassParser`). | Search `testPathDetailsRoadClass` → `road_class` → same registry pattern. |
| 2 | New files under `core/.../routing/ev/` and `core/.../routing/util/parsers/` | Parser sets LEZ flag from OSM tags and/or custom areas on ways (`OSMReader` attaches `custom_areas` to ways ~line 238–262). | Issue #3057 (“ways and relations”); `docs/core/custom-areas-and-country-rules.md`. |
| 3 | [`config-example.yml`](https://github.com/zec0816/graphhopper/blob/master/config-example.yml) | Add `low_emission_zone` to `graph.encoded_values`. | `api-doc.md`: path details must match configured encoded values. |
| 4 | [`docs/web/api-doc.md`](https://github.com/zec0816/graphhopper/blob/master/docs/web/api-doc.md) | Document `details=low_emission_zone` and interval format `[from, to, value]`. | Search `details` in `docs/web/api-doc.md` (~line 48). |

**Note:** [`RouteResource.java`](https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/resources/RouteResource.java) (lines 102, 129) already passes `details` into `GHRequest`. For this CR it is expected to be **retest only**, not part of the SIS, unless new validation for unknown detail names is added.

---

## B2. Dependency analysis with tools

### Technique 1: Static analysis (IntelliJ IDEA *Find Usages* and *Call Hierarchy*)

<table>
  <tr>
    <td align="center">
      <img src="./b2_intellij_find_usages.png" alt="B2 IntelliJ Find Usages" width="800"><br>
      <em>Figure B2.1: Find Usages on <code>PathDetailsBuilderFactory.createPathDetailsBuilders</code></em>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center">
      <img src="./b2_intellij_call_hierarchy.png" alt="B2 IntelliJ Call Hierarchy" width="800"><br>
      <em>Figure B2.2: Call Hierarchy on <code>PathMerger.setPathDetailsBuilders</code></em>
    </td>
  </tr>
</table>

**What the tools showed (Figures B2.1–B2.2):**
- **Find Usages** on `PathDetailsBuilderFactory.createPathDetailsBuilders` (Figure B2.1): **1 usage** in production code — `PathDetailsFromEdges.java` line **65** (`pathBuilderFactory.createPathDetailsBuilders(...)` inside `calcDetails`). No test-class callers for this method.
- **Call Hierarchy** on `PathMerger.setPathDetailsBuilders` (Figure B2.2): **2 callers** — `Router.createPathMerger` (`com.graphhopper.routing`, lines **325** in `Router.java`) and `MapMatchingResource.match` (line **159**). Under `Router.createPathMerger`, usages include `Router.routeAlt` and `Router.concatenatePaths`.
- I did **not** use Call Hierarchy on `RouteResource.doGet()` (Jersey entry via reflection); `/route` + `details` wiring is confirmed with Technique 2 (Figure B2.3).

### Technique 2: Text search for data and configuration dependencies (`grep` / IntelliJ *Find in Files*)

**(a) Who requests `details` on `/route`?**

<table>
  <tr>
    <td align="center">
      <img src="./b2_grep_route_details.png" alt="B2 grep route details" width="800"><br>
      <em>Figure B2.3: Search for <code>PATH_DETAILS</code>, <code>setPathDetails</code>, <code>details=</code></em>
    </td>
  </tr>
</table>

**What the search showed (Figure B2.3):** `rg` on `web-bundle`, `web-api`, and `web/src/test` found:
- `RouteResource.java` — import `PATH_DETAILS` line **46**; `@QueryParam(PATH_DETAILS)` line **102**; `setPathDetails(pathDetails)` line **129**.
- `MapMatchingResource.java` — lines **50**, **100**, **`setPathDetailsBuilders`** line **159**.
- `Parameters.Details.PATH_DETAILS = "details"` in `Parameters.java` line **205**; `GHRequest.setPathDetails` line **226**.
- `RouteResourceTest.java` — `setPathDetails` in `testPathDetailsRoadClass` (line **274**), `testPathDetails` (**291**), `testPathDetailsStreet` (**328**), and average-speed test (**339**). Also `RouteResourceClientHCTest.java` line **407**.
- `PtMVTResource.java` line **57** (out of scope for this CR but shows the same query-param name).

**(b) How are path detail names resolved?**

<table>
  <tr>
    <td align="center">
      <img src="./b2_grep_path_details_factory.png" alt="B2 grep PathDetailsBuilderFactory" width="800"><br>
      <em>Figure B2.4: <code>PathDetailsBuilderFactory</code> — <code>hasEncodedValue</code> (line 85), typed builders (lines 84–101), error (line 106)</em>
    </td>
  </tr>
</table>

**What the search showed (Figure B2.4):** `createPathDetailsBuilders` is defined at line **37**. For each requested name, line **85** skips unknown encoded values (`!evl.hasEncodedValue`); lines **88–98** attach `BooleanDetails`, `EnumDetails`, etc. If a requested name cannot be resolved, line **106** throws `IllegalArgumentException: Cannot find the path details: …`. Therefore `low_emission_zone` must be configured in `graph.encoded_values` **and** present on the graph after import.

### Technique 3: Version history (`git log` co-change / `git blame`)

<table>
  <tr>
    <td align="center">
      <img src="./b2_git_cochange.png" alt="B2 git co-change" width="800"><br>
      <em>Figure B2.5: Files that changed together with <code>DefaultImportRegistry.java</code> / <code>PathDetailsBuilderFactory.java</code></em>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center">
      <img src="./b2_git_blame.png" alt="B2 git blame" width="800"><br>
      <em>Figure B2.6 (optional): <code>git blame</code> on path-details section in <code>RouteResourceTest</code></em>
    </td>
  </tr>
</table>

**What the history showed (Figures B2.5–B2.6):**
- **`git log`** on `DefaultImportRegistry.java` and `PathDetailsBuilderFactory.java` together (Figure B2.5): many commits touch **both** files when new encoded values gain path-detail support — e.g. `971065678` (hgv road access), `f1493d3a9` (`urban_density`), `ec5d520c1` (truck access #3392). That supports registering `low_emission_zone` beside existing import units, not changing the factory loop for each CR.
- **`git blame`** on `RouteResourceTest.java` lines **271–295** (Figure B2.6): `testPathDetailsRoadClass()` from **2019** (Peter); nearby `testPathDetails` / assertions on `RoadClass.KEY` from **2017–2020** (Robin, easbar, Andi). A new LEZ test should follow the same pattern next to line **274**.

### Technique 4: AI assistant (Cursor)

**Prompt used (summary):**  
For GraphHopper issue #3057, a client requests `GET /route` with `details=low_emission_zone`. Starting from `RouteResource` and the existing path-details pipeline (`road_class` / `testPathDetailsRoadClass`), list candidate components for impact analysis: import registration, encoded values on edges, core classes that build `paths[].details`, related REST resources, and tests. Give file paths and line references only.

**Verified in the repo (not copied unchecked):**
- **Accepted after Techniques 1–3:** `MapMatchingResource` shares `details` / `setPathDetailsBuilders` (Figure B2.3); `PathDetailsFromEdges` → `createPathDetailsBuilders` (Figure B2.1); `Router` / `MapMatchingResource` → `PathMerger.setPathDetailsBuilders` (Figure B2.2); co-change history for registry + factory (Figure B2.5).
- **Corrected:** Cursor initially treated **`RouteResource` as modify** — reading lines **102** and **129** shows only `setPathDetails`; B3 marks it **retest only** (B4 false positive).
- **Corrected:** Line range for the factory loop is **84–101** (error at **106**), not “84–94” only.
- **`InfoResource` / `OSMReader`:** kept in CIS as **retest** / data dependencies from #3057 and custom-area docs; not used as primary B2 evidence.

---

## B3. Build the CIS with ripple levels

| # | Component (path) | Dependency type | Ripple level | How found | Action | AI |
|---|---|---|---|---|---|---|
| 1 | New LEZ `EncodedValue` + `TagParser` | — | **SIS** | #3057, `DefaultImportRegistry` pattern | **Modify** | |
| 2 | `DefaultImportRegistry.java` | Configuration / import | **SIS** | B1, grep registry | **Modify** | |
| 3 | `config-example.yml` | Configuration | **SIS** | `graph.encoded_values` | **Modify** | |
| 4 | `docs/web/api-doc.md` | Documentation | **SIS** | Public API | **Modify** | |
| 5 | `RouteResourceTest.java` | Call: HTTP `/route` + `details` | **1** | `testPathDetailsRoadClass` line **274** (Figure B2.3, B2.6) | **Modify**: assert `low_emission_zone` intervals | |
| 6 | `PathDetailsBuilderFactory.java` | Call / data | **1** | Lines **84–101** / error **106** (Figure B2.4) | **Retest** (modify only if custom builder needed) | |
| 7 | `PathDetailsFromEdges.java` | Call | **2** | Calls `createPathDetailsBuilders` line **65** (Figure B2.1); `calcDetails` from `PathMerger` line **158** | **Retest only** | |
| 8 | `PathMerger.java` | Call | **2** | `setPathDetailsBuilders` callers Figure B2.2 | **Retest only** | |
| 9 | `RouteResource.java` | Call | **2** | Forwards `details` lines **102**, **129** (Figure B2.3) | **Retest only** | |
| 10 | `Router.java` | Call | **2** | `createPathMerger` → `setPathDetailsBuilders` line **325** (Figure B2.2) | **Retest only** | |
| 11 | `MapMatchingResource.java` | Call | **2** | `details` param lines **50**, **100**, **159** (Figure B2.3) | **Retest only** | |
| 12 | `OSMReader.java` | Data | **2** | `custom_areas` on ways for parsers (B1, #3057) | **Retest** or minor touch | |
| 13 | `InfoResource` (`/info` encoded_values) | Data | **2** | Clients discover allowed detail names | **Retest only** | |
| 14 | `NavigateResource` / `InstructionsFromEdges` | — | — | Teammate CRs (#3072, ETA) | **Out of scope** | |
| 15 | `IsochroneResource` / isochrone `index.js` | — | — | Teammate isochrone map CR | **Out of scope** | |

<table>
  <tr>
    <td align="center">
      <img src="./b3_dependency_graph.png" alt="B3 dependency graph" width="900"><br>
      <em>Figure B3: Ripple levels — SIS → level 1 → level 2 → JSON response / tests</em>
    </td>
  </tr>
</table>

**Figure B3 layout (top → bottom).** Mermaid auto-layout often draws level 2 above SIS if you paste a `flowchart` into mermaid.live, so **`b3_dependency_graph.png` above is the submitted figure** (fixed row order: SIS, then level 1, then level 2, then JSON). Main ripple spine: `DefaultImportRegistry` → `PathDetailsBuilderFactory` → `PathDetailsFromEdges` ← `PathMerger` ← (`RouteResource` / `Router` / `MapMatchingResource`) → `paths[].details.low_emission_zone`; `RouteResourceTest` → same JSON; dashed: `api-doc.md` and `InfoResource` → `RouteResource`.

---

## B4. Check your estimate

### Path traced by hand: SIS → level 2

1. **Client:** `GET /route?point=…&point=…&profile=car&details=low_emission_zone` (repeat `details=` for multiple keys, per `api-doc.md`).
2. **`RouteResource.doGet` (lines 102, 129):** builds `GHRequest` with `setPathDetails(pathDetails)`.
3. **`GraphHopper.route`:** computes shortest path; **`PathMerger`** configured with `requestedPathDetails` containing `low_emission_zone`.
4. **`PathMerger` (line 158):** `PathDetailsFromEdges.calcDetails(...)` walks routed edges.
5. **`PathDetailsBuilderFactory` (lines 84–101):** for name `low_emission_zone`, `hasEncodedValue` then `BooleanDetails` (if boolean EV) or other typed builders; missing names fail at line **106**.
6. **Response JSON:** `paths[0].details.low_emission_zone` → array of `[from_ref, to_ref, value]` as documented for other details.

**Import path (enables step 5):** OSM way tags + optional `custom_areas` polygons → LEZ parser during import → bits stored on edges → read at step 5. **Requires graph reimport** after deploying new encoded value.

### Likely false positives

- **`RouteResource` listed as modify** — today it only forwards `details`; no LEZ-specific logic.
- **`InstructionsFromEdges` / navigation JSON** — information-only CR does not change turn instructions.
- **Contraction-hierarchy / A* classes** — same route geometry; only edge attribute reads for details.

### Possible missing items (DIS)

1. **Graph reimport** — operators must rebuild `graph-cache`; easy to miss in planning.
2. **OSM relations** for LEZ multipolygons (#3057)—may need extra import logic not in v1 CIS.
3. **`custom_areas.directory`** — LEZ boundaries supplied as GeoJSON in deployment config.
4. **Teammate changes on same endpoint** — out-of-bounds error JSON, ETA on instructions, waypoint limits: same `/route` but different response branches; run smoke retests after integration.

---

## B5. Effort, risk and tool reflection

**Size of the change:**

| | Count | Components |
|---|---|---|
| **Modify** | **7** | (1–2) new LEZ `EncodedValue` + `TagParser` source files; (3) `DefaultImportRegistry.java`; (4) `config-example.yml`; (5) `docs/web/api-doc.md`; (6) `RouteResourceTest.java`; (7) one test import fixture (OSM snippet or custom-area GeoJSON in test resources) |
| **Retest only** | **6** | `PathDetailsBuilderFactory.java`, `PathMerger.java`, `PathDetailsFromEdges.java`, `RouteResource.java`, `MapMatchingResource.java`, `InfoResource.java` |

Estimate **3 person-days** for v1 (ways + custom areas, relations out of scope). A second delivery including OSM relations is **not** included in this count.

**Risk: MEDIUM.**  
New import-time data and public API contract; incorrect LEZ polygons/tags misinform users but do not block routing; reimport mandatory; scope creep on #3057 relations. Lower than a routing-algorithm change; higher than a JSON-only add on a single endpoint with no import.

**Tool reflection:**

| Tool | Strength | Limitation |
|---|---|---|
| IntelliJ Find Usages / Call Hierarchy (static) | Precise Java chain from `PathDetailsBuilderFactory` / `PathMerger` | Blind to Jersey HTTP entry (`RouteResource.doGet` callers empty) |
| Text search (`grep`) | Finds `details=`, tests, `MapMatchingResource` across modules | Lexical noise; must filter unrelated “details” strings |
| `git log` / `git blame` (history) | Shows how encoded values and path details evolved together | Co-change is correlation; not proof of dependency |
| Cursor (AI assistant) | Suggested CIS candidates and the `/route` → details chain quickly | Wrong unless checked; e.g. overstated `RouteResource` as modify until lines 102/129 were read |