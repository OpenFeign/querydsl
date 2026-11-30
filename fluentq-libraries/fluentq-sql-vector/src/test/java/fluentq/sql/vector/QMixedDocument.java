/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.vector;

import static fluentq.core.types.PathMetadataFactory.forVariable;

import fluentq.core.types.dsl.ArrayPath;
import fluentq.core.types.dsl.NumberPath;
import fluentq.sql.ColumnMetadata;
import fluentq.sql.RelationalPathBase;
import fluentq.vector.VectorPath;
import java.sql.Types;

public class QMixedDocument extends RelationalPathBase<Object> {

  private static final long serialVersionUID = 4113251958741233815L;

  public static final QMixedDocument mixedDocument = new QMixedDocument("mixed_document");

  public final NumberPath<Long> id = createNumber("id", Long.class);

  public final NumberPath<Double> score = createNumber("score", Double.class);

  public final VectorPath embedding = new VectorPath(forProperty("embedding"));

  public final VectorPath scores = new VectorPath(forProperty("scores"));

  public final ArrayPath<float[], Float> weights = createArray("weights", float[].class);

  public QMixedDocument(String variable) {
    super(Object.class, forVariable(variable), null, "mixed_document");
    addMetadata(id, ColumnMetadata.named("id").ofType(Types.BIGINT));
    addMetadata(score, ColumnMetadata.named("score").ofType(Types.DOUBLE));
    addMetadata(
        embedding, ColumnMetadata.named("embedding").ofType(Types.OTHER).withTypeName("vector"));
    addMetadata(scores, ColumnMetadata.named("scores").ofType(Types.ARRAY).withTypeName("_float4"));
    addMetadata(weights, ColumnMetadata.named("weights").ofType(Types.ARRAY));
  }
}
