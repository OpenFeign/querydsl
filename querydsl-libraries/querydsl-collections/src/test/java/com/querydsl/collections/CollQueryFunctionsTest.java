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
package com.querydsl.collections;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.dsl.Expressions;
import java.util.List;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class CollQueryFunctionsTest {

  @Test
  public void coalesce() {
    assertThat(CollQueryFunctions.coalesce("1", null)).isEqualTo("1");
    assertThat(CollQueryFunctions.coalesce(null, "1", "2")).isEqualTo("1");
    assertThat(CollQueryFunctions.coalesce((Integer) null, null)).isNull();
  }

  @Test
  @Disabled
  public void likeSpeed() {
    // 3015
    final var iterations = 1000000;
    var start = System.currentTimeMillis();
    for (var i = 0; i < iterations; i++) {
      CollQueryFunctions.like("abcDOG", "%DOG");
      CollQueryFunctions.like("DOGabc", "DOG%");
      CollQueryFunctions.like("abcDOGabc", "%DOG%");
    }
    var duration = System.currentTimeMillis() - start;
    System.err.println(duration);
  }

  @Test
  public void like() {
    assertThat(CollQueryFunctions.like("abcDOG", "%DOG")).isTrue();
    assertThat(CollQueryFunctions.like("DOGabc", "DOG%")).isTrue();
    assertThat(CollQueryFunctions.like("abcDOGabc", "%DOG%")).isTrue();
  }

  @Test
  public void like_with_special_chars() {
    assertThat(CollQueryFunctions.like("$DOG", "$DOG")).isTrue();
    assertThat(CollQueryFunctions.like("$DOGabc", "$DOG%")).isTrue();
  }

  @Test
  public void like_with_regex_metacharacters() {
    assertThat(CollQueryFunctions.like("A+B", "A+B")).isTrue();
    assertThat(CollQueryFunctions.like("AAAB", "A+B")).isFalse();
    assertThat(CollQueryFunctions.like("$DOGabc", "$DOG%")).isTrue();
    assertThat(CollQueryFunctions.like("DOGabc", "$DOG%")).isFalse();
    assertThat(CollQueryFunctions.like("a.c1", "a.c%")).isTrue();
    assertThat(CollQueryFunctions.like("abc1", "a.c%")).isFalse();
    assertThat(CollQueryFunctions.like("C(1)", "C(%")).isTrue();
    assertThat(CollQueryFunctions.like("C1", "C(%")).isFalse();
    assertThat(CollQueryFunctions.like("A+B12", "A+B%")).isTrue();
    assertThat(CollQueryFunctions.like("AAAB12", "A+B%")).isFalse();
    assertThat(CollQueryFunctions.like("Plan (draft) 2", "%(draft)%")).isTrue();
    assertThat(CollQueryFunctions.like("Final draft", "%(draft)%")).isFalse();
    assertThat(CollQueryFunctions.like("[x] done", "[x]%")).isTrue();
    assertThat(CollQueryFunctions.like("x done", "[x]%")).isFalse();
    assertThat(CollQueryFunctions.like("a|b1", "a|b%")).isTrue();
    assertThat(CollQueryFunctions.like("b1", "a|b%")).isFalse();
    assertThat(CollQueryFunctions.like("C:\\dir\\f", "C:\\dir%")).isTrue();
    assertThat(CollQueryFunctions.like("C:5ir", "C:\\dir%")).isFalse();
    assertThat(CollQueryFunctions.like("a*b1", "a*b_")).isTrue();
    assertThat(CollQueryFunctions.like("aab1", "a*b_")).isFalse();
    assertThat(CollQueryFunctions.like("a?b1", "a?b%")).isTrue();
    assertThat(CollQueryFunctions.like("ab1", "a?b%")).isFalse();
    assertThat(CollQueryFunctions.like("a{2}1", "a{2}%")).isTrue();
    assertThat(CollQueryFunctions.like("aa1", "a{2}%")).isFalse();
  }

  @Test
  public void like_across_lines() {
    assertThat(CollQueryFunctions.like("first\nend", "%end")).isTrue();
    assertThat(CollQueryFunctions.like("first\nends", "%end")).isFalse();
    assertThat(CollQueryFunctions.like("a\nb", "a_b")).isTrue();
    assertThat(CollQueryFunctions.like("a\n\nb", "a_b")).isFalse();
  }

  @Test
  public void like_with_escape() {
    assertThat(CollQueryFunctions.like("50% off", "50!%%", '!')).isTrue();
    assertThat(CollQueryFunctions.like("50! off", "50!%%", '!')).isFalse();
    assertThat(CollQueryFunctions.like("a_b", "a!_b", '!')).isTrue();
    assertThat(CollQueryFunctions.like("axb", "a!_b", '!')).isFalse();
    assertThat(CollQueryFunctions.like("a!b", "a!!b", '!')).isTrue();
    assertThat(CollQueryFunctions.like("a!!b", "a!!b", '!')).isFalse();
    assertThat(CollQueryFunctions.like("abc!", "a%!", '!')).isTrue();
    assertThat(CollQueryFunctions.like("abc", "a%!", '!')).isFalse();
    assertThat(CollQueryFunctions.like("ab", "a!b", '!')).isTrue();
    assertThat(CollQueryFunctions.like("a!b", "a!b", '!')).isFalse();
  }

  @Test
  public void likeIgnoreCase_with_special_chars() {
    assertThat(CollQueryFunctions.likeIgnoreCase("a+b12", "A+B%")).isTrue();
    assertThat(CollQueryFunctions.likeIgnoreCase("aaab12", "A+B%")).isFalse();
    assertThat(CollQueryFunctions.likeIgnoreCase("a_b", "A!_%", '!')).isTrue();
    assertThat(CollQueryFunctions.likeIgnoreCase("axb", "A!_%", '!')).isFalse();
  }

  @Test
  public void like_in_collection_query() {
    var value = Expressions.stringPath("value");
    var data = List.of("A+B12", "AAAB12");
    var query = CollQueryFactory.from(value, data);
    assertThat(query.where(value.like("A+B%")).select(value).fetch()).containsExactly("A+B12");
  }
}
