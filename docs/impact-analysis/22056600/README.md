# CR: Show the reachable area on the isochrone map page
 
## A1. Describe and classify the CR
 
**Change Request:** When a user clicks a point on the isochrone debug page (`http://localhost:8989/maps/isochrone/`), the page should display the size of the area that can be reached within the chosen time limit, for example *"Reachable in 600 s: 23.4 km²"*. To support this, the `/isochrone` API returns a new property, `area_km2`, for every polygon it sends back.
 
**Issue Link:** None. This is a self-written CR.
 
**Classification: Perfective maintenance (ISO/IEC 14764).**
The existing page and API work correctly, and the CR introduces a new user-visible feature to improve existing functionality. It does not address a fault, adapt to environmental changes, or prevent future faults.
 
---

## A2. Position impact analysis in the maintenance process

According to **ISO/IEC 14764**, impact analysis is conducted in **Phase 2: Problem and Modification Analysis**. Similarly, in **IEEE 1219**, it is conducted in **Phase 2: Analysis**.

**Input for my CR** (Following the ISO input list):
- **Modification request:** The CR, *"Show the reachable area on the isochrone map page"*.
- **System baseline / System repository:** The fork at the latest commit, including its git history.
- **Functional requirements / Interface requirements:** The `/isochrone` interface in `docs/web/api-doc.md` (line 253-269) and the debug page described in `README.md` (line 169).
- **Configuration status information:** `config-example.yml` (For example, whether `gtfs.file` is set).

**Decision it supports:** The phase decides whether to approve the CR and which option to implement.

- **Impact analysis:** The change is small and low-risk (B5).
- **Approved modification:** The CR can be approved.
- **Recommended option:** Add the area to both `IsochroneResource` and `PtIsochroneResource`. Changing only `IsochroneResource` would leave the page showing "undefined" for the `pt` profile (B4).
- **Test strategy:** Update the 2 isochrone tests and retest the other components in the CIS (B3).
 
---
 
## A3. Define the impact sets
 
| Set | Definition | For this CR |
|---|---|---|
| **SIS**: Starting Impact Set | Components we first assume the CR to change, before any analysis.| `IsochroneResource.java`, `isochrone/index.js`, `isochrone/index.html`, `docs/web/api-doc.md` |
| **CIS**: Candidate Impact Set | SIS plus the components that our analysis tools predict might be affected by the CR. | SIS + the 10 components in the B3 table (filter, bundle, application, CSS, tests, `SPTResource`, `JsonFeature`, `PtIsochroneResource`, `PtIsochroneTest`) |
| **AIS**: Actual Impact Set | Components that are actually changed after the CR is implemented. | Expected: the 4 SIS items + `PtIsochroneResource` + `IsochroneResourceTest` + `IsochroneResourceUtilTest` |
| **FPIS**: False Positive Impact Set | Components we predicted would be affected but that did not need to change: FPIS = (CIS ∪ DIS) \ AIS.| `SPTResource`, `JsonFeature`, plus the retest-only items (`GraphHopperBundle`, `GraphHopperApplication`, `PtRedirectFilter`, `index.css`, `PtIsochroneTest`) |
| **DIS**: Discovered Impact Set | Components that turn out to be affected during implementation, even though they were not in the CIS.| Candidates (B4): `config.yml` `gtfs.*` settings, subclasses of `IsochroneResource` outside the repo, and external API clients |
 
---

## A4. Traceability versus dependency analysis

**Traceability analysis** follows links between different software artifacts, such as requirements, design, code and tests, either across models (horizontal) or within one model (vertical). 

**Dependency analysis** follows syntactic dependencies between code components, such as one method calling another, using call graphs and dependency graphs.

**Difference:** Traceability analysis follows links between different software artifacts, while dependency analysis follows links between parts of the code.

I mainly rely on **dependency analysis.** GraphHopper has no requirements specification, design model or traceability matrix. Its only related documentation, `README.md` (line 169) and the `/isochrone` parameter list in `docs/web/api-doc.md`, does not link the feature to any classes or tests, so there are no traceability links to follow. The code is the only reliable source, so I trace its dependencies with Find Usages, Call Hierarchy, text search and git history (B2).
 
---
 
## B1. Identify the SIS
 
|  | Component (Path)| What Changes | How Found|
|---|---|---|---|
| 1 | index.html (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/resources/com/graphhopper/maps/isochrone/index.html) | `#hint` box: add an element for the area text | **Traced from the user interface:** `README.md` names `/maps/isochrone/`, and `GraphHopperApplication.java` maps `/maps/` to the resource folder `/com/graphhopper/maps/`, whose `isochrone/index.html` is the page. |
| 2 | index.js (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/resources/com/graphhopper/maps/isochrone/index.js)| `fetchAndDrawIsoline()`: read `data.polygons[0].properties.area_km2` and write it into `#hint`. Clear it in `fetchAndDrawSPT()` / `removeIsoLayers()`. | **Traced from the user interface:** `index.html` loads `index.js`; the click handler `map.on('click')` calls `_updateIsochrone()`, which calls `fetchAndDrawIsoline()`. Note: Vue is mounted only on `#menu`, and `#hint` is outside it, so the text must be set with plain DOM code. |
| 3 | IsochroneResource.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/resources/IsochroneResource.java) | `doGet()` feature loop: add properties.put("area_km2", …). Add a static helper next to degreesFromMeters() to convert JTS polygon area from degrees² to km². | **Keyword search:** The request URL in `index.js` contains `/isochrone`, and a search of the Java code for `@Path("isochrone")` leads to IsochroneResource. Reading its `doGet()` method shows where the polygon properties are built.|
| 4 | api-doc.md (https://github.com/zec0816/graphhopper/blob/master/docs/web/api-doc.md)| `## Isochrone`: document the new `area_km2` response property | **Keyword search:** Search for "Isochrone" in `docs/`. |
 
---
 
## B2. Dependency analysis with tools 
### Technique 1: static analysis (IntelliJ IDEA *Find Usages* and *Call Hierarchy*)

<table>
  <tr>
    <td align="center">
      <img src="./b2_intellij_find_usages.png" alt="B2 IntelliJ Find Usages" width="800"><br>
      <em>Figure B2.1: IntelliJ Find Usages on <code>IsochroneResource</code></em>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center">
      <img src="./b2_intellij_call_hierarchy.png" alt="B2 IntelliJ Call Hierarchy" width="800"><br>
      <em>Figure B2.2: IntelliJ Call Hierarchy (callers of <code>doGet()</code>)</em>
    </td>
  </tr>
</table>
 
**What it shows:**

- **Find Usages** on class `IsochroneResource` finds 5 usages in project files:
  - **Usage in .class:** `GraphHopperBundle.java`(line 301), `environment.jersey().register(IsochroneResource.class)`. This is a configuration dependency: the class is registered with Jersey at start-up.
  - **Class static member access:** `IsochroneResourceUtilTest.java` (line 36 and line 48) call the static helper `IsochroneResource.degreesFromMeters()`. This is a call dependency.
  - The other 2 results (line 36 and line 44 of `IsochroneResource.java`) are the class referring to itself.
  - It also matched `logs/graphhopper.log`(line 29), where Jersey reports at start-up that `GET /isochrone` is served by `IsochroneResource`.
- **Call Hierarchy** on `IsochroneResource.doGet()` shows **no callers**. The method is invoked by Jersey through reflection when an HTTP request arrives, so static analysis cannot see `index.js`, `IsochroneResourceTest` (which only calls the URL) or the `PtRedirectFilter` path. That gap is why techniques 2 to 4 are needed.
 
### Technique 2: text search for data and configuration dependencies (`grep` / IntelliJ *Find in Files*)
 
**(a) Who requests the `/isochrone` endpoint?**

<table>
  <tr>
    <td align="center">
      <img src="./b2_grep_isochrone_endpoint.png" alt="B2 grep isochrone endpoint" width="800"><br>
      <em>Figure B2.3: Text search for the <code>/isochrone</code> endpoint</em>
    </td>
  </tr>
</table>

This finds the dependents that are invisible to technique 1:
- `index.js` (line 205) builds the URL as a **string**;
- `PtRedirectFilter.java` (line 37-38) rewrites `/isochrone` to **`/isochrone-pt`** when `profile=pt`;
- `PtIsochroneResource.java` (line 61) is the class that then answers;
- `IsochroneResourceTest` and `PtIsochroneTest` call the endpoint over HTTP.
 
It also shows noise: `IsochroneExample.java` (line 51) matches only because of a folder name.
 
**(b) Where is the response JSON written and read? (data dependency)**

<table>
  <tr>
    <td align="center">
      <img src="./b2_grep_data_dependency.png" alt="B2 grep data dependency" width="800"><br>
      <em>Figure B2.4: Text search for the response JSON keys (data dependency)</em>
    </td>
  </tr>
</table>

- `IsochroneResource` writes `properties` (line 141-146) and `polygons` (line 159).
- `PtIsochroneResource.wrap()` writes its own `properties` with only `bucket` (line 214-216).
- `index.js` reads `data.polygons[0]` (line 210) and `data.info.took` (line 208).
 
So the page is coupled to **both** resources through JSON keys, not through Java calls.
 
### Technique 3: version history (`git log` co-change and `git blame`)

<table>
  <tr>
    <td align="center">
      <img src="./b2_git_cochange.png" alt="B2 git co-change" width="800"><br>
      <em>Figure B2.5: Files that changed together with <code>IsochroneResource.java</code> and <code>index.js</code> (git log)</em>
    </td>
  </tr>
</table>

- `IsochroneResource.java` has 98 commits. The files that changed together with it most often were:
  - `SPTResource` (42 times)
  - `IsochroneResourceTest` (17; it was at `web/src/test/java/com/graphhopper/http/resources/` before being moved to `.../application/resources/`)
  - `GraphHopperBundle` (16)
  - `PtIsochroneResource` (15)
- `index.js` has 7 commits; `index.html` changed with it in 5 of them.

<table>
  <tr>
    <td align="center">
      <img src="./b2_git_blame.png" alt="B2 git blame" width="800"><br>
      <em>Figure B2.6: History of the lines to be changed (git blame)</em>
    </td>
  </tr>
</table>

`git blame` shows:
- The properties block (line 138-149) dates from 2019-2020, with one 2024 change that added `copyrights` (`710b821a75`). That commit also touched `PtIsochroneResource` (line 220), which confirms that the two classes get the same kind of change.
- `fetchAndDrawIsoline()` was last rewritten in 2022 (`37380c01ac`).

### Technique 4: AI assistant (Claude Code)

**Prompt used:**

In this GraphHopper repo, a CR adds an "area_km2" property to each polygon returned by the /isochrone endpoint (IsochroneResource.java) and shows it in the #hint box of the debug page. Apart from IsochroneResource.java, index.js and index.html, which other classes or files could be affected? Consider: (1) how the /maps/isochrone/ page is served, (2) what styles the #hint box, and (3) which class carries the polygon properties in the response. Give file paths and line numbers only, no code changes.

**Suggestions checked against the code:**
- `GraphHopperApplication.java` (line 45): `AssetsBundle` serves `/maps/` from the resource folder, so the page is delivered by configuration.
- `isochrone/index.css`: linked by `index.html` (line 31) and styles `#hint` (line 47-52).
- `JsonFeature.java`: `doGet()` builds the polygon properties with it (line 138-140). Confirmed, but it is a likely false positive because `properties` is a generic `Map<String, Object>`.

These three items are marked **AI** in the CIS table.

---
## B3. Build the CIS with ripple levels

|  | Component (Path) | Dependency Type | Ripple Level | How Found | Action | AI Assistant |
|---|---|---|---|---|---|---|
| 1 | IsochroneResourceTest.java (https://github.com/zec0816/graphhopper/blob/master/web/src/test/java/com/graphhopper/application/resources/IsochroneResourceTest.java) | Call: HTTP `GET /isochrone` (line 80-347) + co-change ×17 | 1 | grep (Figure B2.3), git log (Figure B2.5) | **Modify**: assert `area_km2 > 0` next to the existing property checks (line 322-323) |  |
| 2 | IsochroneResourceUtilTest.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/test/java/com/graphhopper/resources/IsochroneResourceUtilTest.java) | Call: Static helper `degreesFromMeters()` (line 36, line 48) | 1 | IntelliJ Find Usages (Figure B2.1) | **Modify**: add a unit test for the new area helper |  |
| 3 | GraphHopperBundle.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/http/GraphHopperBundle.java) | Configuration: Jersey `register` (line 301); PT branch (line 304-326) + co-change ×16 | 1 | IntelliJ Find Usages (Figure B2.1), grep (Figure B2.3), git log (Figure B2.5) | Retest only |  |
| 4 | GraphHopperApplication.java (https://github.com/zec0816/graphhopper/blob/master/web/src/main/java/com/graphhopper/application/GraphHopperApplication.java) | Configuration: `AssetsBundle` serves `/maps/` (line 45) | 1 | Traced from the user interface (B1) | Retest only | AI |
| 5 | PtRedirectFilter.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/http/PtRedirectFilter.java) | Configuration: Pre-matching URL rewrite (line 37-42) | 1 | grep (Figure B2.3) | Retest only |  |
| 6 | index.css (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/resources/com/graphhopper/maps/isochrone/index.css) | Configuration: Stylesheet linked by `index.html` (line 31); styles `#hint` (line 47-52) | 1 | Reading `index.html` (line 31) | Retest only (visual check) | AI |
| 7 | SPTResource.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/resources/SPTResource.java) | Co-change ×42; the same page calls `/spt` (`index.js`, line 171) | 1 | git log (Figure B2.5) | Retest only (**likely false positive**) |  |
| 8 | JsonFeature.java (https://github.com/zec0816/graphhopper/blob/master/web-api/src/main/java/com/graphhopper/util/JsonFeature.java) | Data: Carries the `properties` map used in `doGet()` (line 138-140) | 1 | Reading `doGet()` (line 138-140) | Retest only (**likely false positive**) | AI |
| 9 | PtIsochroneResource.java (https://github.com/zec0816/graphhopper/blob/master/web-bundle/src/main/java/com/graphhopper/resources/PtIsochroneResource.java) | Configuration: Reached through #5 + Data: must also return `area_km2` + co-change ×15 | 2 | grep (Figures B2.3, B2.4), git log (Figure B2.5); missed by Find Usages | **Modify** `wrap()` (line 211-222) |  |
| 10 | PtIsochroneTest.java (https://github.com/zec0816/graphhopper/blob/master/web/src/test/java/com/graphhopper/application/resources/PtIsochroneTest.java) | Call: HTTP `GET /isochrone?vehicle=pt` (line 76, line 98) | 3 | grep (Figure B2.3) | Retest only (optionally add an assertion) |  |

<table>
  <tr>
    <td align="center">
      <img src="./b3_dependency_graph.png" alt="B3 dependency graph" width="900"><br>
      <em>Figure B3: Ripple Effect from the SIS using Dependency Graph</em>
    </td>
  </tr>
</table>
 
---
 
## B4. Check your estimate
 
### Path Traced by Hand: SIS to Level 2
1. **`index.js` (line 152-153)**: a click calls `_updateIsochrone(e.lngLat)`.
2. **`index.js` (line 157-162)**: `showSpt` is false, so it calls `fetchAndDrawIsoline()`.
3. **`index.js` (line 205)**: `fetch("/isochrone?profile=" + profile + …)`. When the profile is `pt` (offered by `/info` only if `gtfs.file` is configured, `InfoResource` line 106-107), it also adds `pt.earliest_departure_time`.
4. **Level 1, `PtRedirectFilter.filter()` (line 29-30)**: the filter is `@PreMatching` and is registered in `GraphHopperBundle` (line 326) only when `gtfs.file` is set. `shouldRedirect()` (line 47-50) returns true because `"pt".equals(profile)`.
5. **`PtRedirectFilter` (line 37-42)**: the path `isochrone` is rewritten to `/isochrone-pt` and the `profile`/`vehicle` parameters are removed.
6. **Level 2, `PtIsochroneResource`** (`@Path("isochrone-pt")` line 61): `doGet()` line 92 → `computeIsoline()` line 176 → `wrap(isoline)` line 205.
7. **`wrap()` (line 211-222)** only puts `bucket`, so the response has **no `area_km2`**, and back in `index.js` (line 210) the new code would display "undefined km²".
 
The two endpoints' JSON already diverges today: `index.js` (line 208) logs `data.info.took`, which is `undefined` for `pt` because `PtIsochroneResource.Response.Info` (line 82-84) has no `took` field.
 
**Conclusion:** `PtIsochroneResource` really is impacted and must be modified (option (b) in A2). IntelliJ's Find Usages and Call Hierarchy cannot see this path, because it consists of a URL string, an HTTP request and a reflection-based pre-matching filter.
 
### Likely false positives
 
- **`SPTResource`.** Version history ranks it as the strongest co-change partner (42 commits), and the same page calls `/spt` (`index.js`). However, `/spt` returns CSV columns, not polygons, and the area is shown only in isoline mode, so nothing in it reads or writes `area_km2`. It is in the CIS but not in the AIS.
- **`JsonFeature`.** doGet() puts the polygon properties into it, so it looks like a data dependency, but properties is already a generic Map<String, Object>, so adding a key needs no change to the class.
 
### Possible missing items (DIS)
 
1. **Configuration file (`config.yml`).** Whether the `pt` path exists at all depends on `gtfs.file`, which is checked at runtime in `GraphHopperBundle` and `InfoResource`. No static tool connects a YAML setting to `PtIsochroneResource`; a team that never tests with GTFS data would ship the "undefined" bug.
2. **Inheritance outside the repository.** The Javadoc of `IsochroneResource.createStart()`says *"Override this to support profiles that are not part of the config"*. Downstream projects may subclass `IsochroneResource`, and those subclasses are not in this repository, so no tool here can find them.
3. **External API consumers.** API clients, and the separately downloaded `graphhopper-maps` front-end (`web-bundle/pom.xml`), might parse `/isochrone` strictly. Adding a property is backward compatible, but this cannot be checked from inside the repository.
 
---
 
## B5. Effort, risk and tool reflection
 
**Size of the Change:**
 
| | Count | Components |
|---|---|---|
| Modify | **7** | `IsochroneResource`, `index.js`, `index.html`, `api-doc.md`, `PtIsochroneResource`, `IsochroneResourceTest`, `IsochroneResourceUtilTest` |
| Retest only | **7** | `GraphHopperBundle`, `GraphHopperApplication`, `PtRedirectFilter`, `index.css`, `PtIsochroneTest`, `SPTResource`, `JsonFeature` |
 
This is roughly 10-15 lines of Java, about 10 lines of JavaScript/HTML, 2-3 new test assertions and 1 documentation row: about one person-day including testing. It spans three modules (`web-bundle`, `web`, `web-api`/docs) but needs no redesign.
 
**Risk: LOW.** The change only adds a JSON property and a line of text. Existing clients ignore unknown properties, and the existing tests check that keys are present, not that they are absent, so they keep passing.
 
Residual risks that keep it from being "none":
- The hidden `pt` path (B4);
- Accuracy of the degrees² to km² conversion (the polygon is in lon/lat, so the helper must scale by `DistanceCalcEarth.METERS_PER_DEGREE`² × cos(latitude));
- With `full_geometry=true` the geometry is a `MultiPolygon`, so the helper must handle that type too.
 
**Tool Reflection:**
| Tool | Strength | Limitation |
|---|---|---|
| IntelliJ Find Usages / Call Hierarchy (Static) | Exact and complete for Java references; quickly confirmed the registration (`GraphHopperBundle`, line 301) and the helper callers (`IsochroneResourceUtilTest`, line 36 and line 48). | Blind to anything reached through reflection, HTTP or strings: Call Hierarchy for `doGet()` is empty, and it never shows `index.js` or `PtRedirectFilter`. |
| Text Search (`grep`) | Works across languages (Java, JS, HTML) and found the hidden redirect path (`PtRedirectFilter`, line 37-38) and the JSON key dependencies. | Purely lexical, so it produces noise that must be filtered by hand, for example `IsochroneExample` (line 51), which matches only because of a folder name. |
| `git log` / `git blame` (Version History) | Reveals logical coupling that the code does not show (`PtIsochroneResource` co-changed 15 times) and where the code came from. | Co-change is correlation, not dependency: `SPTResource` is the top co-change partner (42 times) but is a likely false positive, and renamed files split the counts. |
| AI Assistant (Claude Code) | Quickly suggested items the other tools did not show: how the page is served (`GraphHopperApplication`, line 45), its styling (`index.css`) and the class carrying the properties (`JsonFeature`). | Can over-predict or be wrong: `JsonFeature` turned out to be a likely false positive, so every suggestion had to be checked against the code before it went into the CIS. |
