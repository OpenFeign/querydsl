# AGENTS.md

This file provides guidance to AI coding assistants when working with the **8.x (fluentQ)** codebase in this repository.

## Overview of the 8.x Branch

In the 8.x release, the project has been renamed from **Querydsl** to **fluentQ**, utilizing the `fluentq.*` package prefix.

* **fluentq-libraries/** and **fluentq-tooling/**: These contain the active codebase. They use the `fluentq` package structure and must be the sole target of code edits and updates.
* **querydsl/**: Contains the legacy backwards compatibility wrappers (`com.querydsl.*` package structure). These files are **automatically generated** from the fluentq source code. Do **NOT** edit files in `querydsl/` directly.

## Upstream Merge and Patch Workflow

Because file paths and package namespaces differ between the upstream `master` branch and the `8.x` branch, direct git merges or cherry-picks will conflict or target the wrong directories.

To apply a commit or a `.patch`/`.diff` file from `master` to `8.x`, run:
```bash
python3 scripts/apply-upstream-patch.py <commit-hash-or-patch-file>
```

This helper script will:
1. Extract the git diff from the specified commit hash or file.
2. Automatically rewrite file paths (e.g. `querydsl-libraries` -> `fluentq-libraries`).
3. Automatically translate namespaces (e.g. `com.querydsl` -> `fluentq`).
4. Apply the translated diff to your current working tree.
5. Automatically run the wrapper generator script `scripts/generate-compat-wrappers.py` to regenerate the backwards-compatibility layer.

## Porting master changes after the split

On 8.x the stateless parts of the SQL query, clause and factory hierarchies are interfaces with default methods, shared by JDBC and R2DBC. Master keeps the old class layout, so some master files no longer map one-to-one onto 8.x files. `scripts/split-map.json` is the porting map: for each affected master file it lists the 8.x destination files and a porting note.

The dialect leaf queries extend `AbstractSQLQuery` / `AbstractR2DBCQuery` directly and implement their dialect's `*CommonQuery` interface. If you make a new method for a specific dialect that only adds flags, put it on that dialect's `*CommonQuery` interface. If the method needs state or changes the result type `T`, put it in the leaf class.

`scripts/apply-upstream-patch.py` reads `scripts/split-map.json`:

- It applies the files that are not in the map first, in one step. If that fails, the script exits with status 1 and the working tree is untouched.
- The script does not apply hunks of files marked `manual`. It prints `PORT MANUALLY: <master path>` with the 8.x destination files. It writes the translated hunks to a `*.manual.patch` file.
- Files marked `check` are applied with `git apply --reject`. Files marked `move` are applied the same way, to their destination file. If a file has rejected hunks, it is reported as `PORT MANUALLY` with its `.rej` file. If a file applies cleanly, it is reported as `CHECK`.
- If anything needs a manual port, the script exits with status 2. It does not regenerate the compat layer. Port the flagged hunks, delete the `.rej` files, and then run `python3 scripts/generate-compat-wrappers.py`.

Every PR that moves more methods into these interfaces must update `scripts/split-map.json`.

### JPA and Hibernate Reactive mix-ins

`fluentq-hibernate-reactive` shares two default-method mix-ins with `fluentq-jpa`, so master's `AbstractReactiveHibernateQuery` delegates do not exist on 8.x:

| master | 8.x |
|---|---|
| `JPAQueryBase`, `JPQLQuery`, `JPQLSubQuery` and `AbstractReactiveHibernateQuery` join, `from`, `on` and `fetchJoin` methods | `fluentq.jpa.JPQLJoinableQuery` default methods |
| `AbstractReactiveHibernateQuery` and `AbstractHibernateQuery` `setCacheable`, `setCacheRegion`, `setComment`, `setFlushMode`, `setReadOnly` | `fluentq.jpa.hibernate.HibernateOptionsQuery` default methods |
| `AbstractHibernateQuery` `cacheable`, `readOnly`, `cacheRegion`, `comment`, `flushMode` fields and the reactive `QueryOptions` fields for them | `fluentq.jpa.hibernate.HibernateQueryOptions` |

On 8.x `JPQLQuery<T, Q>` and `JPQLSubQuery<T, Q>` carry the self type `Q` and extend `JPQLJoinableQuery<Q>`, so a master change to a join method of `JPAQueryBase`, `JPQLQuery` or `JPQLSubQuery` goes to `JPQLJoinableQuery` only. `JPQLQuery<T>` on master is `JPQLQuery<T, ?>` on 8.x. `setLockMode` stays on each query, because Hibernate ORM 8 takes one lock mode per query and Hibernate Reactive takes one per alias.

### SQL templates removed on 8.x

On 8.x the optional SQL modules contribute to the plain dialect templates through `fluentq.sql.SQLTemplatesExtension` (registered with `@AutoService`, which writes the `META-INF/services` file at compile time), so their dialect-specific templates (`PostGISTemplates`, `PostgreSQLJsonTemplates`, `PGvectorTemplates`, ...) no longer exist. `scripts/split-map.json` marks each of them `manual` and names the extension class whose `registry.registerDialect(...)` entry gets the change. Changes to the shared helpers (`JsonOperatorSqlPatterns`, `SpatialTemplatesSupport`, `VectorOperatorSqlPatterns`, `FullTextSqlPatterns`) and to the types still apply directly.

## Releases (alphas)

8.x ships pre-releases named `8.0-alphaN` while `8.0-SNAPSHOT` stays the development version. Do not use `scripts/release.sh` for them as it stands: it derives the release from the pom version, so it would tag `8.0` and move the branch to `8.1-SNAPSHOT`. Cut an alpha by hand:

1. Set `fluentq_version` and `querydsl_version` in `docs/_config.yml` to the alpha, through a PR.
2. `./mvnw -B versions:set -DnewVersion=8.0-alphaN -DgenerateBackupPoms=false -DprocessAllModules=true`. Every tracked `pom.xml` changes and nothing else; no `-SNAPSHOT` may remain.
3. Commit the poms by explicit path as `prepare release 8.0-alphaN`, then `git tag -s -m "release 8.0-alphaN" 8.0-alphaN`.
4. `versions:set` back to `8.0-SNAPSHOT` and commit as `[ci skip] updating versions to next development iteration 8.0-SNAPSHOT`.
5. Push the tag, then the branch. The tag push starts `.github/workflows/deploy.yml`; the same workflow can be started for an existing tag with `gh workflow run deploy.yml --ref 8.x -f ref=8.0-alphaN`.
6. Check that Maven Central serves the new version before anything else: a green deploy run is not proof. Then create the GitHub release with `--prerelease --latest=false` and set the alpha as patched version on the advisories it fixes.

Maven 4 does not bind `central-publishing-maven-plugin` to the `deploy` phase, so the workflow calls its `publish` goal. Two things keep the upload identical to what Maven 3 produced: `-Dmaven.consumer.pom=false` (otherwise every module gains a `-consumer.pom`), and `skipPublishing` on the sundr-generated BOM sub-builds, because sundr's goal filter does nothing on Maven 4. The BOMs that get published are the committed `fluentq-bom` and `querydsl-bom` modules, as flattened poms.

`8.0-alpha3` was uploaded to the Central Portal by hand from the tag, as a signed bundle of the `-Prelease` build's source poms, flattened BOM poms and jars, because the workflow at that tag published nothing.

## Build and Verification Commands

### Essential Build Commands
- `./mvnw clean install` - Build the entire project.
- `./mvnw clean install -Pquickbuild` - Skip tests and validation for faster builds.
- `./mvnw -Pdev verify` - Run tests locally with the development profile (excludes external databases).
- `./mvnw -Pexamples clean install` - Verify and build the canary examples to ensure legacy compatibility is intact.

### Compatibility Pack Generation
If you manually change any code in the `fluentq-` directories, always regenerate the compatibility wrappers by running:
```bash
python3 scripts/generate-compat-wrappers.py
```
