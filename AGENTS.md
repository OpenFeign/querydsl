# AGENTS.md

Guidance for coding agents working in this repository. Build commands and the
module layout are in [`CLAUDE.md`](CLAUDE.md); the 8.x branch and how it diverges
from `master` are described under [8.x branch](#8x-branch).

## Branches

- **`master` is the 7.x line.** It stays backwards compatible: additive changes and
  bug fixes only. japicmp checks every module against the last 7.x release
  (`japicmp.baseline` in the root `pom.xml`) and fails the build on any binary or
  source incompatibility.
- **`8.x` is the next major (fluentQ).** It targets Jakarta Persistence 4.0,
  EclipseLink 6 and Hibernate 8; those CI jobs stay optional until each reaches GA.

Target `8.x`, not `master`, for:

- **JPA 4 work**: Jakarta Persistence 4.0, Hibernate 8, EclipseLink 6.
- **Any breaking change**: binary or source API breaks, removals, changed default
  behaviour, raising the minimum Java/JPA/Hibernate baseline, or anything japicmp
  flags against the last 7.x release.

`8.x` has a different source layout (`fluentq-*` modules, `fluentq.*` packages), so
PRs for it must be written against that layout, not ported from a `master` diff.
`master` is synced into `8.x` by porting each change into fluentq and then
`git merge -s ours`, never a plain merge; see [`AGENTS.md` on `8.x`](https://github.com/OpenFeign/querydsl/blob/8.x/AGENTS.md)
and [8.x branch](#8x-branch).

## 8.x branch

`8.x` forked from `master` at `52a3965fb` ("ci: trigger build, deploy and codeql
workflows on 8.x branch") and takes `master` in through regular sync merges. Check
how far apart they are with `git merge-base origin/master origin/8.x` and
`git rev-list --count origin/8.x..origin/master`.

The 8.x side is documented in [`AGENTS.md` on `8.x`](https://github.com/OpenFeign/querydsl/blob/8.x/AGENTS.md):
the source layout, the upstream patch workflow, `scripts/split-map.json` and the build
commands. Read it before porting anything.

### What 8.x introduced

- **fluentQ rename**: `com.querydsl.*` becomes `fluentq.*`. The source lives in
  `fluentq-libraries/` and `fluentq-tooling/`, and only those are edited.
  `querydsl/` holds `com.querydsl.*` compatibility wrappers generated from it by
  `scripts/generate-compat-wrappers.py`; never edit them by hand.
- **`fluentq-tooling/fluentq-rewrite`**: an OpenRewrite recipe that migrates from
  Querydsl to fluentQ (`META-INF/rewrite/querydsl.yml`), documented in
  `docs/migration-8.md`.
- **Default-method mix-ins**: the stateless SQL query, clause and factory layers are
  interfaces with default methods shared by JDBC and R2DBC, so some `master` files
  no longer map one-to-one onto 8.x files.
- **SQL templates extensions**: the optional SQL modules register with the plain
  dialect templates through `fluentq.sql.SQLTemplatesExtension`, so dialect-specific
  templates such as `PostGISTemplates` and `PostgreSQLJsonTemplates` are gone.
- **Porting scripts**: `scripts/apply-upstream-patch.py` and `scripts/split-map.json`.

### Module mapping

| `master` | 8.x source | 8.x compat wrapper |
|---|---|---|
| `querydsl-libraries/querydsl-<name>` | `fluentq-libraries/fluentq-<name>` | `querydsl/querydsl-libraries/querydsl-<name>` |
| `querydsl-tooling/querydsl-<name>` | `fluentq-tooling/fluentq-<name>` | `querydsl/querydsl-tooling/querydsl-<name>` |

Wrappers exist for collections, core, guava, jpa, jpa-spring, kotlin, mongodb,
r2dbc, scala, spatial, sql, sql-json, sql-spatial and sql-spring, and for every
tooling module except cassandra-codegen and rewrite. cassandra, lucene,
sql-fulltext, sql-vector and vector have no wrapper. `fluentq-rewrite` exists only
on 8.x. A module added to `master` after the last sync, such as
`querydsl-hibernate-reactive`, has no 8.x counterpart until it is ported.

### Syncing master into 8.x

Port each `master` change with `scripts/apply-upstream-patch.py` as described in
[`AGENTS.md` on `8.x`](https://github.com/OpenFeign/querydsl/blob/8.x/AGENTS.md),
then record the merge with `git merge -s ours` so no `master` layout paths leak
into 8.x. Expect conflicts from the package rename, from `pom.xml` versions and
dependencies changed on both sides, and from documentation.

## Releases

Regular releases (a 7.x minor from `master`, an `8.0-alphaN` from `8.x`) go through
CI: run `scripts/release.sh`, which pushes the tag, and `.github/workflows/deploy.yml`
publishes to Maven Central.

### Security advisory fixes

Fix every supported major line. Future patch releases publish the full reactor,
including every BOM-managed module and classifier, at the same version as the BOM.
Previously published partial releases and their mixed-version BOMs stay unchanged.

1. **Branch from the latest release tag of the line**, not from a snapshot. Use the
   public maintenance branches `5.x` and `6.x`; create the branch from the tag if it
   does not exist yet. `master` and `8.x` can instead cut a regular release that
   includes the fix.
2. **Bump the whole reactor** to the new patch version, including parents and the
   BOM. Keep all in-project dependencies on that version.
3. **BOM:** regenerate from that line's modules and packaging descriptors. Every
   packaged managed coordinate, including classifiers such as
   `querydsl-apt:jar:jakarta`, must be built and published at the BOM version. See the BOM checks in
   [`CONTRIBUTING.md`](CONTRIBUTING.md#bom-and-patch-releases).
4. **Build and sign the full reactor** (excluding test-only modules):
   - pass `-Deasyjacoco.skip=true`;
   - on 6.x, move `.mvn/extensions.xml` aside while building and pass `-DjacocoArgLine=`;
   - on 5.x, pass `-Dsort.skip=true` and run with JDK 21.

   For lines using a manual bundle, include every managed module and classifier,
   plus parent POMs, sources and javadoc, with `.asc`, `.md5` and `.sha1` files in
   a Maven repository layout. Verify the bundle against the BOM before uploading.
5. **Upload the bundle** to the Central Portal with
   `POST https://central.sonatype.com/api/v1/publisher/upload?publishingType=USER_MANAGED`.
   Poll `/api/v1/publisher/status?id=<id>` until it reports `VALIDATED`, then publish
   with `POST /api/v1/publisher/deployment/<id>`. Confirm the files are on
   `repo1.maven.org` before announcing the release.
6. **Advisory:** list one affected range per line, each with its patched version, and
   add an entry for the old `com.querydsl` coordinates with no patched version. Then
   request a CVE and publish the advisory.

## Reviewing Pull Requests

A plain "review <PR>" request gets the lightweight review below. `/review` is the thorough one, and it runs only when the maintainer types it.

### Lightweight review

Do one pass yourself: no subagents, no published report.

1. Check the state with `gh pr view <n> --json mergeable,mergeStateStatus,baseRefName,maintainerCanModify` and `gh pr checks <n>`. Name each failing check, and tell a known flake apart from a real failure.
2. Read the whole diff and the linked issue, and check:
   - **Compatibility**: public API and runtime behaviour, including what goes over the wire. A changed default is a blocker on a minor release line. Fix it by making the new behaviour configurable with the old one as the default, not by moving the PR to the next major branch.
   - **Security**: untrusted input reaching URLs, headers, queries, deserialization, file paths or logs; new dependencies; secrets.
   - **Tests**: new tests fail without the fix. Existing assertions change only for a stated reason. No `containsAnyOf` or `satisfiesAnyOf` assertions.
   - **The rules in this file.**
3. Report in the terminal. Give a verdict: merge, merge after fixes, or needs a decision. Then give two lists: **Worth doing** (blocking, or cheap and clearly better) and **Skip** (one line each on why). Then give the PR's size in files and lines added and removed.

### Landing it

Do this when asked to do the worth items, or when the request already says merge.

- Push to the contributor's branch so they keep the author credit. Don't open a replacement PR.
- Resolve conflicts yourself by merging the base branch in. Don't rebase a branch that has other people's commits. Never comment asking the contributor to rebase, merge or fix nits.
- Run the affected modules' tests before pushing.
- Report the PR's size before and after your changes.
- Approve, then enable auto-merge with `gh pr merge <n> --auto --squash`. Don't use `--admin` unless told to.
- A PR comment says only what you changed and why. If it reverses something a maintainer asked for earlier in the thread, say so and apologise.

Stop and ask only for decisions that belong to the maintainer: a redesign, a breaking change, or which branch to target.
