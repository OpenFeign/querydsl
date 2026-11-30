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

On 8.x the stateless parts of the SQL query, clause and factory hierarchies are interfaces with default methods (see `docs/design/query-mixins.md`). Master keeps the old class layout, so some master files no longer map one-to-one onto 8.x files:

| Change on master in | Lands on 8.x in |
|---|---|
| `sql.mysql.AbstractMySQLQuery`, `r2dbc.mysql.AbstractR2DBCMySQLQuery` (deleted) | `fluentq.sql.mysql.MySQLQueryOps`, once for JDBC and R2DBC; state goes to the leaf `MySQLQuery` / `R2DBCMySQLQuery` |
| `sql.postgresql.AbstractPostgreSQLQuery`, `r2dbc.postgresql.AbstractR2DBCPostgreQuery` (deleted) | `fluentq.sql.postgresql.PostgreSQLQueryOps`; `distinctOn` on `fluentq.sql.DistinctOn`; state on `PostgreSQLQuery` / `CockroachDBQuery` / `R2DBCPostgreQuery` |
| `sql.oracle.AbstractOracleQuery` (deleted) | `fluentq.sql.oracle.OracleQueryOps`, or the leaf `OracleQuery` |
| `sql.mssql.AbstractSQLServerQuery`, `r2dbc.mssql.AbstractR2DBCSQLServerQuery` (deleted) | `fluentq.sql.mssql.SQLServerQueryOps`, or the leaf `SQLServerQuery` / `R2DBCSQLServerQuery` |
| `r2dbc.mssql.SQLServerTableHints`, `r2dbc.mssql.SQLServerGrammar` (deleted) | `fluentq.sql.mssql.SQLServerTableHints`, `fluentq.sql.mssql.SQLServerGrammar`, shared by JDBC and R2DBC |
| `sql.teradata.AbstractTeradataQuery` (deleted) | `fluentq.sql.teradata.TeradataQuery` |
| `forUpdate`/`forShare` in `AbstractSQLQuery`, `AbstractR2DBCQuery` | `fluentq.sql.RowLocking` |
| joins, `on`, `with`, `withRecursive`, `addFlag`, `addJoinFlag`, `from(Expression)`, `from(SubQueryExpression, Path)` in `ProjectableSQLQuery`, `ProjectableR2DBCQuery`, `SQLCommonQuery`, `R2DBCCommonQuery` | `fluentq.sql.SQLJoinOps` and `fluentq.sql.SQLQueryFeatures`; `RelationalFunctionCall` joins and `from(RelationalPath...)` on `SQLCommonQuery`, the R2DBC variants on `R2DBCCommonQuery` |
| `returning(Expression...)` in the `AbstractSQL{Insert,Update,Delete}Clause` | `fluentq.sql.dml.ReturningClause` |
| insert variants in `MySQLCompatibleQueryFactory`, `R2DBCMySQLQueryFactory` | generic `fluentq.sql.mysql.MySQLCompatibleQueryFactory<I>`; `replace` on `MySQLQueryFactory` and `SingleStoreQueryFactory` |
| state, execution, serialization, union, `crossJoin`, `lateral`, `tableSample` | unchanged class |

The dialect leaf queries extend `AbstractSQLQuery` / `AbstractR2DBCQuery` directly and implement their dialect's `*QueryOps`. A new per-dialect method that only adds flags goes on that interface; one that needs state or changes the result type `T` goes on the leaf class.

`scripts/split-map.json` lists these files. `scripts/apply-upstream-patch.py` reads it:

- hunks of `moved` files are not applied; the script prints `PORT MANUALLY: <master path>` with the 8.x targets and writes the translated hunks to a `*.manual.patch` file;
- `split` files are applied with `git apply --reject`; a file with rejected hunks is reported as `PORT MANUALLY` with its `.rej` file, a clean one as `CHECK`;
- when anything is flagged the script exits with status 2 and does not regenerate the compat layer; port the flagged hunks, delete the `.rej` files, then run `python3 scripts/generate-compat-wrappers.py`.

Every PR that moves more methods into mix-ins must extend the table above and `scripts/split-map.json`.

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
