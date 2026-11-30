package com.querydsl.sql;

import com.querydsl.core.JoinExpression;
import com.querydsl.core.JoinFlag;
import com.querydsl.core.types.ExpressionUtils;
import java.io.Serial;

@Deprecated
final class LateralJoinFlag extends JoinFlag {

  @Serial private static final long serialVersionUID = -2164508377092394851L;

  static final LateralJoinFlag INSTANCE = new LateralJoinFlag();

  private LateralJoinFlag() {
    super(ExpressionUtils.template(Object.class, "lateral "), Position.BEFORE_TARGET);
  }

  static boolean isLateral(JoinExpression join) {
    for (JoinFlag flag : join.getFlags()) {
      if (flag instanceof LateralJoinFlag) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean equals(Object obj) {
    return obj instanceof LateralJoinFlag;
  }

  @Override
  public int hashCode() {
    return LateralJoinFlag.class.hashCode();
  }

  @Serial
  private Object readResolve() {
    return INSTANCE;
  }
}
