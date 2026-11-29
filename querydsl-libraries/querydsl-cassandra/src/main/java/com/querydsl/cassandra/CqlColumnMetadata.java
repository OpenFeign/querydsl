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
package com.querydsl.cassandra;

import com.datastax.oss.driver.api.core.CqlIdentifier;
import java.io.Serial;
import java.io.Serializable;

/**
 * CQL name and primary key role of a property of a {@link CqlEntityPathBase}.
 *
 * @param name CQL column name
 * @param role role of the column in the primary key
 * @param position zero-based position within the partition key or the clustering columns
 */
public record CqlColumnMetadata(CqlIdentifier name, Role role, int position)
    implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  public enum Role {
    PARTITION_KEY,
    CLUSTERING,
    REGULAR
  }

  public boolean isPrimaryKey() {
    return role != Role.REGULAR;
  }
}
