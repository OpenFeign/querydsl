package com.querydsl.sql;

import com.querydsl.core.JoinExpression;
import com.querydsl.core.JoinFlag;
import com.querydsl.core.types.ExpressionUtils;
import java.io.Serial;
import java.math.BigDecimal;
import org.jetbrains.annotations.Nullable;

@Deprecated
final class TableSampleFlag extends JoinFlag {

  @Serial private static final long serialVersionUID = 4127703385961474383L;

  private final TableSampleMethod method;

  private final BigDecimal percent;

  @Nullable private final Long seed;

  TableSampleFlag(TableSampleMethod method, BigDecimal percent, @Nullable Long seed) {
    super(ExpressionUtils.template(Object.class, ""), Position.END);
    this.method = method;
    this.percent = percent;
    this.seed = seed;
  }

  @Nullable
  static String serialize(JoinExpression join, SQLTemplates templates) {
    for (JoinFlag flag : join.getFlags()) {
      if (flag instanceof TableSampleFlag sample) {
        return templates.getTableSample(sample.method, sample.percent, sample.seed);
      }
    }
    return null;
  }

  @Override
  public boolean equals(Object obj) {
    return obj instanceof TableSampleFlag;
  }

  @Override
  public int hashCode() {
    return TableSampleFlag.class.hashCode();
  }
}
