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
package com.querydsl.jpa.hibernate;

import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.ParamNotSetException;
import com.querydsl.core.types.dsl.Param;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.query.CommonQueryContract;
import org.hibernate.type.BasicTypeReference;
import org.hibernate.type.StandardBasicTypes;

/**
 * {@code HibernateUtil} provides static utility methods for Hibernate
 *
 * @author tiwe
 */
@Deprecated
public final class HibernateUtil {

  private static final Set<Class<?>> BUILT_IN =
      Set.of(
          Boolean.class,
          Byte.class,
          Character.class,
          Double.class,
          Float.class,
          Integer.class,
          Long.class,
          Short.class,
          String.class,
          BigDecimal.class,
          byte[].class,
          Byte[].class,
          java.util.Date.class,
          java.util.Calendar.class,
          java.sql.Date.class,
          java.sql.Time.class,
          java.sql.Timestamp.class,
          java.util.Locale.class,
          java.util.TimeZone.class,
          java.util.Currency.class,
          Class.class,
          java.io.Serializable.class,
          java.sql.Blob.class,
          java.sql.Clob.class);

  private static final Map<Class<?>, BasicTypeReference<?>> TYPES;

  static {
    Map<Class<?>, BasicTypeReference<?>> builder = new HashMap<>();
    builder.put(Byte.class, StandardBasicTypes.BYTE);
    builder.put(Short.class, StandardBasicTypes.SHORT);
    builder.put(Integer.class, StandardBasicTypes.INTEGER);
    builder.put(Long.class, StandardBasicTypes.LONG);
    builder.put(BigInteger.class, StandardBasicTypes.BIG_INTEGER);
    builder.put(Double.class, StandardBasicTypes.DOUBLE);
    builder.put(Float.class, StandardBasicTypes.FLOAT);
    builder.put(BigDecimal.class, StandardBasicTypes.BIG_DECIMAL);
    builder.put(String.class, StandardBasicTypes.STRING);
    builder.put(Character.class, StandardBasicTypes.CHARACTER);
    builder.put(Date.class, StandardBasicTypes.DATE);
    builder.put(Boolean.class, StandardBasicTypes.BOOLEAN);
    TYPES = Collections.unmodifiableMap(builder);
  }

  private HibernateUtil() {}

  public static void setConstants(
      CommonQueryContract query, List<Object> constants, Map<ParamExpression<?>, Object> params) {
    var values = resolveConstants(constants, params);
    for (var i = 0; i < values.size(); i++) {
      setValueWithNumberedLabel(query, i + 1, values.get(i));
    }
  }

  public static List<Object> resolveConstants(
      List<Object> constants, Map<ParamExpression<?>, Object> params) {
    List<Object> values = new ArrayList<>(constants.size());
    for (Object constant : constants) {
      var val = constant instanceof Param<?> param ? requireParam(params, param) : constant;
      values.add(
          val instanceof Object[] array && !BUILT_IN.contains(val.getClass())
              ? Arrays.asList(array)
              : val);
    }
    return values;
  }

  private static Object requireParam(Map<ParamExpression<?>, Object> params, Param<?> param) {
    var val = params.get(param);
    if (val == null) {
      throw new ParamNotSetException(param);
    }
    return val;
  }

  private static void setValueWithNumberedLabel(
      CommonQueryContract query, Integer key, Object val) {
    if (val instanceof Collection<?> collection) {
      query.setParameterList(key, collection);
    } else {
      query.setParameter(key, val);
    }
  }

  public static BasicTypeReference getType(Class<?> clazz) {
    return TYPES.get(clazz);
  }
}
