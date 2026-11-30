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
package com.querydsl.lucene;

import java.math.BigDecimal;
import java.util.Collection;
import org.apache.lucene.document.DoubleField;
import org.apache.lucene.document.DoublePoint;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.FloatField;
import org.apache.lucene.document.FloatPoint;
import org.apache.lucene.document.IntField;
import org.apache.lucene.document.IntPoint;
import org.apache.lucene.document.LongField;
import org.apache.lucene.document.LongPoint;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.search.MatchNoDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.SortField;
import org.jetbrains.annotations.Nullable;

enum PointType {
  INT(SortField.Type.INT) {
    @Override
    Number narrow(Number value) {
      return exactly(value, () -> decimal(value).intValueExact());
    }

    @Override
    Query toExactNumberQuery(String field, Number value) {
      return IntPoint.newExactQuery(field, value.intValue());
    }

    @Override
    Query toNumberSetQuery(String field, Collection<Number> values) {
      return IntPoint.newSetQuery(field, values.stream().mapToInt(Number::intValue).toArray());
    }

    @Override
    Query toNumericRangeQuery(
        String field, @Nullable Number min, @Nullable Number max, boolean inclusive) {
      var lower = min != null ? min.intValue() : Integer.MIN_VALUE;
      var upper = max != null ? max.intValue() : Integer.MAX_VALUE;
      if (!inclusive && min != null) {
        if (lower == Integer.MAX_VALUE) {
          return MatchNoDocsQuery.INSTANCE;
        }
        lower++;
      }
      if (!inclusive && max != null) {
        if (upper == Integer.MIN_VALUE) {
          return MatchNoDocsQuery.INSTANCE;
        }
        upper--;
      }
      return IntPoint.newRangeQuery(field, lower, upper);
    }

    @Override
    IndexableField field(String name, Number value) {
      return new IntField(name, value.intValue(), Store.YES);
    }
  },
  LONG(SortField.Type.LONG) {
    @Override
    Number narrow(Number value) {
      return exactly(value, () -> decimal(value).longValueExact());
    }

    @Override
    Query toExactNumberQuery(String field, Number value) {
      return LongPoint.newExactQuery(field, value.longValue());
    }

    @Override
    Query toNumberSetQuery(String field, Collection<Number> values) {
      return LongPoint.newSetQuery(field, values.stream().mapToLong(Number::longValue).toArray());
    }

    @Override
    Query toNumericRangeQuery(
        String field, @Nullable Number min, @Nullable Number max, boolean inclusive) {
      var lower = min != null ? min.longValue() : Long.MIN_VALUE;
      var upper = max != null ? max.longValue() : Long.MAX_VALUE;
      if (!inclusive && min != null) {
        if (lower == Long.MAX_VALUE) {
          return MatchNoDocsQuery.INSTANCE;
        }
        lower++;
      }
      if (!inclusive && max != null) {
        if (upper == Long.MIN_VALUE) {
          return MatchNoDocsQuery.INSTANCE;
        }
        upper--;
      }
      return LongPoint.newRangeQuery(field, lower, upper);
    }

    @Override
    IndexableField field(String name, Number value) {
      return new LongField(name, value.longValue(), Store.YES);
    }
  },
  FLOAT(SortField.Type.FLOAT) {
    @Override
    Number narrow(Number value) {
      var narrowed = value.floatValue();
      return exactly(value, () -> same(narrowed, value) ? narrowed : null);
    }

    @Override
    Query toExactNumberQuery(String field, Number value) {
      return FloatPoint.newExactQuery(field, value.floatValue());
    }

    @Override
    Query toNumberSetQuery(String field, Collection<Number> values) {
      var floats = new float[values.size()];
      var i = 0;
      for (Number value : values) {
        floats[i++] = value.floatValue();
      }
      return FloatPoint.newSetQuery(field, floats);
    }

    @Override
    Query toNumericRangeQuery(
        String field, @Nullable Number min, @Nullable Number max, boolean inclusive) {
      var lower = min != null ? min.floatValue() : Float.NEGATIVE_INFINITY;
      var upper = max != null ? max.floatValue() : Float.POSITIVE_INFINITY;
      if (!inclusive && min != null) {
        lower = FloatPoint.nextUp(lower);
      }
      if (!inclusive && max != null) {
        upper = FloatPoint.nextDown(upper);
      }
      return FloatPoint.newRangeQuery(field, lower, upper);
    }

    @Override
    IndexableField field(String name, Number value) {
      return new FloatField(name, value.floatValue(), Store.YES);
    }
  },
  DOUBLE(SortField.Type.DOUBLE) {
    @Override
    Number narrow(Number value) {
      var narrowed = value.doubleValue();
      return exactly(value, () -> same(narrowed, value) ? narrowed : null);
    }

    @Override
    Query toExactNumberQuery(String field, Number value) {
      return DoublePoint.newExactQuery(field, value.doubleValue());
    }

    @Override
    Query toNumberSetQuery(String field, Collection<Number> values) {
      return DoublePoint.newSetQuery(
          field, values.stream().mapToDouble(Number::doubleValue).toArray());
    }

    @Override
    Query toNumericRangeQuery(
        String field, @Nullable Number min, @Nullable Number max, boolean inclusive) {
      var lower = min != null ? min.doubleValue() : Double.NEGATIVE_INFINITY;
      var upper = max != null ? max.doubleValue() : Double.POSITIVE_INFINITY;
      if (!inclusive && min != null) {
        lower = DoublePoint.nextUp(lower);
      }
      if (!inclusive && max != null) {
        upper = DoublePoint.nextDown(upper);
      }
      return DoublePoint.newRangeQuery(field, lower, upper);
    }

    @Override
    IndexableField field(String name, Number value) {
      return new DoubleField(name, value.doubleValue(), Store.YES);
    }
  };

  private final SortField.Type sortType;

  PointType(SortField.Type sortType) {
    this.sortType = sortType;
  }

  SortField.Type sortType() {
    return sortType;
  }

  /** Converts a value to this type, failing when it does not fit exactly */
  abstract Number narrow(Number value);

  abstract Query toExactNumberQuery(String field, Number value);

  abstract Query toNumberSetQuery(String field, Collection<Number> values);

  abstract Query toNumericRangeQuery(
      String field, @Nullable Number min, @Nullable Number max, boolean inclusive);

  abstract IndexableField field(String name, Number value);

  @Nullable
  static PointType lookup(Class<?> type) {
    if (type == Integer.class || type == Short.class || type == Byte.class) {
      return INT;
    } else if (type == Long.class) {
      return LONG;
    } else if (type == Float.class) {
      return FLOAT;
    } else if (type == Double.class) {
      return DOUBLE;
    }
    return null;
  }

  static PointType of(Class<?> type) {
    var pointType = lookup(type);
    if (pointType == null) {
      throw new UnsupportedOperationException(
          "Numeric type "
              + type.getName()
              + " has no Lucene point field, use Integer, Long, Float or Double");
    }
    return pointType;
  }

  Number exactly(Number value, NarrowingConversion conversion) {
    Number narrowed;
    try {
      narrowed = conversion.convert();
    } catch (ArithmeticException | NumberFormatException e) {
      narrowed = null;
    }
    if (narrowed == null) {
      throw new IllegalArgumentException(
          value + " (" + value.getClass().getName() + ") does not fit exactly in a " + this);
    }
    return narrowed;
  }

  private static boolean same(double narrowed, Number value) {
    if (value instanceof Double || value instanceof Float) {
      return Double.compare(narrowed, value.doubleValue()) == 0;
    }
    return Double.isFinite(narrowed) && new BigDecimal(narrowed).compareTo(decimal(value)) == 0;
  }

  private static BigDecimal decimal(Number value) {
    if (value instanceof BigDecimal bigDecimal) {
      return bigDecimal;
    } else if (value instanceof Double || value instanceof Float) {
      return new BigDecimal(value.doubleValue());
    }
    return new BigDecimal(value.toString());
  }

  @FunctionalInterface
  interface NarrowingConversion {
    @Nullable
    Number convert();
  }
}
