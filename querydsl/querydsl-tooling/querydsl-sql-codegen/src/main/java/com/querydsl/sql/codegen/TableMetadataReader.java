/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.sql.codegen;

import com.querydsl.codegen.EntityType;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

/**
 * {@code TableMetadataReader} reads extra metadata of a table, such as its indexes, after its
 * columns have been read. It can set {@link MetaDataSerializer#PATH_TYPE} on a property or add
 * {@link AdditionalField}s to the entity type. Register readers under {@link
 * SQLCodegenModule#TABLE_METADATA_READERS} from a codegen {@code Extension}.
 */
@FunctionalInterface
@Deprecated
public interface TableMetadataReader {

  void read(DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException;
}
