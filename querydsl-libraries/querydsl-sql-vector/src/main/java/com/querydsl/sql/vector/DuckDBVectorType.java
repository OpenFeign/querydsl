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

import com.querydsl.sql.types.AbstractType;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import org.jetbrains.annotations.Nullable;

/**
 * Binds {@code float[]} to the DuckDB fixed-size {@code FLOAT[n]} array. The driver sends arrays as
 * variable-size lists, so each parameter is cast to {@code float[]} and then to {@code float[n]}.
 * DuckDB 2.0 fails filters that cast a parameter straight to {@code float[n]}.
 */
public class DuckDBVectorType extends AbstractType<float[]> {

  public static final DuckDBVectorType DEFAULT = new DuckDBVectorType();

  public DuckDBVectorType() {
    super(Types.ARRAY);
  }

  @Override
  public Class<float[]> getReturnedClass() {
    return float[].class;
  }

  @Override
  @Nullable
  public float[] getValue(ResultSet rs, int startIndex) throws SQLException {
    var array = rs.getArray(startIndex);
    if (array == null) {
      return null;
    }
    var elements = (Object[]) array.getArray();
    var vector = new float[elements.length];
    for (var i = 0; i < elements.length; i++) {
      vector[i] = ((Number) elements[i]).floatValue();
    }
    return vector;
  }

  @Override
  public void setValue(PreparedStatement st, int startIndex, float[] value) throws SQLException {
    var elements = new Float[value.length];
    for (var i = 0; i < value.length; i++) {
      elements[i] = value[i];
    }
    st.setArray(startIndex, st.getConnection().createArrayOf("FLOAT", elements));
  }

  @Override
  public String getLiteral(float[] vector) {
    return "cast(" + VectorText.format(vector) + " as float[" + vector.length + "])";
  }

  @Override
  public String getParameterTemplate(float[] vector) {
    return "cast(cast({0} as float[]) as float[" + vector.length + "])";
  }
}
