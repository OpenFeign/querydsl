package com.querydsl.example.dao;

import com.querydsl.example.dto.Person;
import fluentq.core.types.Predicate;
import java.util.List;

public interface PersonDao {

  Person findById(long id);

  List<Person> findAll(Predicate... where);

  Person save(Person p);

  long count();

  void delete(Person p);
}
