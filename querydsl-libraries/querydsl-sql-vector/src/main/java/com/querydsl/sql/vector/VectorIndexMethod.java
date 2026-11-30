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
package com.querydsl.sql.vector;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.IndexMethod;
import com.querydsl.sql.schema.UnsupportedDdlException;
import java.util.Locale;

/** Approximate nearest neighbour indexes (pgvector HNSW, MariaDB vector index) by distance. */
public enum VectorIndexMethod implements IndexMethod {
  COSINE("vector_cosine_ops", "cosine"),
  EUCLIDEAN("vector_l2_ops", "euclidean"),
  INNER_PRODUCT("vector_ip_ops", null);

  private final String operatorClassName;

  private final String mariaDbDistance;

  VectorIndexMethod(String operatorClassName, String mariaDbDistance) {
    this.operatorClassName = operatorClassName;
    this.mariaDbDistance = mariaDbDistance;
  }

  @Override
  public String renderIndexKind(DdlDialect dialect) {
    return switch (dialect.getName()) {
      case "POSTGRESQL" -> "";
      case "MARIADB" -> {
        if (mariaDbDistance == null) {
          throw new UnsupportedDdlException(
              dialect, name().toLowerCase(Locale.ROOT).replace('_', ' ') + " vector indexes");
        }
        yield "vector";
      }
      default -> throw new UnsupportedDdlException(dialect, "vector indexes");
    };
  }

  @Override
  public String renderAccessMethod(DdlDialect dialect) {
    return dialect.getName().equals("POSTGRESQL") ? "hnsw" : "";
  }

  @Override
  public String renderOperatorClass(DdlDialect dialect) {
    return dialect.getName().equals("POSTGRESQL") ? operatorClassName : "";
  }

  @Override
  public String renderOptions(DdlDialect dialect) {
    return dialect.getName().equals("MARIADB") ? "distance=" + mariaDbDistance : "";
  }
}
