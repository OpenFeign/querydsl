package com.querydsl.example.jpa.repository;

import static com.querydsl.example.jpa.model.QUser.user;

import com.querydsl.example.jpa.guice.Transactional;
import com.querydsl.example.jpa.model.User;
import fluentq.core.types.Predicate;
import java.util.List;

@Transactional
public class UserRepository extends AbstractRepository<User> {

  @Override
  public User findById(Long id) {
    return find(User.class, id);
  }

  public User save(User user) {
    return persistOrMerge(user);
  }

  public List<User> findAll(Predicate expr) {
    return selectFrom(user).where(expr).fetch();
  }

  public List<User> all() {
    return selectFrom(user).fetch();
  }
}
