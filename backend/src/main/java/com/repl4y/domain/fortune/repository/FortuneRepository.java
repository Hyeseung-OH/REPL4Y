package com.repl4y.domain.fortune.repository;

import com.repl4y.domain.fortune.entity.Fortune;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FortuneRepository extends JpaRepository<Fortune, String> {

}
