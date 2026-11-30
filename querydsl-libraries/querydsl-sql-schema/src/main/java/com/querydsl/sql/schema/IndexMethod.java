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
package com.querydsl.sql.schema;

import java.io.Serializable;

/**
 * A non-default index kind, rendered as {@code create [kind] index name on table [using method]
 * (column [operatorClass], ...) [options]}. Each part is empty when not needed and throws {@link
 * UnsupportedDdlException} when the dialect has no such index.
 */
public interface IndexMethod extends Serializable {

  default String renderIndexKind(DdlDialect dialect) {
    return "";
  }

  default String renderAccessMethod(DdlDialect dialect) {
    return "";
  }

  default String renderOperatorClass(DdlDialect dialect) {
    return "";
  }

  default String renderOptions(DdlDialect dialect) {
    return "";
  }
}
