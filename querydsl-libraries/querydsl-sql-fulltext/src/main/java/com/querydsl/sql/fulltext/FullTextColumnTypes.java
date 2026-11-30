/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.sql.fulltext;

import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.schema.ColumnType;
import com.querydsl.sql.schema.ColumnTypes;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.UnsupportedDdlException;
import java.io.Serial;
import java.sql.Types;

/** Full-text column types for {@code querydsl-sql-schema} tables. */
public final class FullTextColumnTypes {

  private FullTextColumnTypes() {}

  public static ColumnType<TsVectorPath> tsvector() {
    return new TsVectorColumnType();
  }

  /** A varchar column queryable with {@code MATCH ... AGAINST}. */
  public static ColumnType<FullTextStringPath> varchar(int length) {
    return new FullTextStringColumnType(ColumnTypes.varchar(length));
  }

  /** A text column queryable with {@code MATCH ... AGAINST}. */
  public static ColumnType<FullTextStringPath> text() {
    return new FullTextStringColumnType(ColumnTypes.text());
  }

  private static final class TsVectorColumnType implements ColumnType<TsVectorPath> {

    @Serial private static final long serialVersionUID = 6693035587946287187L;

    @Override
    public TsVectorPath createPath(PathMetadata metadata) {
      return new TsVectorPath(metadata);
    }

    @Override
    public int getJdbcType() {
      return Types.OTHER;
    }

    @Override
    public String getDdlTypeName(DdlDialect dialect) {
      if (dialect.getName().equals("POSTGRESQL") || dialect.getName().equals("COCKROACHDB")) {
        return "tsvector";
      }
      throw new UnsupportedDdlException(dialect, "tsvector columns");
    }
  }

  private static final class FullTextStringColumnType implements ColumnType<FullTextStringPath> {

    @Serial private static final long serialVersionUID = -1771305393454932455L;

    private final ColumnType<StringPath> delegate;

    private FullTextStringColumnType(ColumnType<StringPath> delegate) {
      this.delegate = delegate;
    }

    @Override
    public FullTextStringPath createPath(PathMetadata metadata) {
      return new FullTextStringPath(metadata);
    }

    @Override
    public int getJdbcType() {
      return delegate.getJdbcType();
    }

    @Override
    public int getSize() {
      return delegate.getSize();
    }

    @Override
    public String getDdlTypeName(DdlDialect dialect) {
      return delegate.getDdlTypeName(dialect);
    }
  }
}
