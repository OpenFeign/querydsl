package com.querydsl.example.dao;

import com.querydsl.example.dto.Person;
import fluentq.core.types.Predicate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface PersonDao {

  Mono<Person> findById(long id);

  Flux<Person> findAll(Predicate... where);

  Mono<Person> save(Person p);

  Mono<Long> count();

  Mono<Void> delete(Person p);
}
