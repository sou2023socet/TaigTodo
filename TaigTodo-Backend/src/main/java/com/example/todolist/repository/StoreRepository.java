package com.example.todolist.repository;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

@NoRepositoryBean
public interface StoreRepository<T> extends Repository<T, String> {
    <S extends T> S save(S entity);
    <S extends T> List<S> saveAll(Iterable<S> entities);
    Optional<T> findById(String id);
    Iterable<T> findAll();
    long count();
    void delete(T entity);
    void deleteById(String id);
    boolean existsById(String id);
}
