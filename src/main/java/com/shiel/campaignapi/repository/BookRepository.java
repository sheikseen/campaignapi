package com.shiel.campaignapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.Book;

public interface BookRepository  extends JpaRepository<Book, String>{
boolean existsByTitle(String title);

}
