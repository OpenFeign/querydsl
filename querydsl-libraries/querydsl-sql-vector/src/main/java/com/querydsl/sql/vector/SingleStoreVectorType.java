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

/**
 * Binds {@code float[]} to the SingleStore {@code VECTOR(n, F32)} type as little-endian 32-bit
 * floats. SingleStore rejects untyped binary values in vector columns, so each parameter is cast
 * with {@code ? :> vector(n)}.
 */
public class SingleStoreVectorType extends MariaDBVectorType {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final SingleStoreVectorType DEFAULT = new SingleStoreVectorType();

  @Override
  public String getLiteral(float[] vector) {
    return "('" + VectorText.format(vector) + "' :> vector(" + vector.length + "))";
  }

  @Override
  public String getParameterTemplate(float[] vector) {
    return "({0} :> vector(" + vector.length + "))";
  }
}
