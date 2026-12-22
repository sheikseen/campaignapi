package com.shiel.campaignapi.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.dto.BookDto;
import com.shiel.campaignapi.entity.Book;
import com.shiel.campaignapi.repository.BookRepository;

import jakarta.validation.Valid;

@Service
public class BookService {

	private final BookRepository bookRepository;
	private static final Logger logger = LoggerFactory.getLogger(BookService.class);

	public BookService(BookRepository bookRepository) {
		this.bookRepository = bookRepository;
	}

	public Book saveBook(BookDto bookDto) {
		logger.info("Save Book: {}", bookDto);
		try {
			Book book = new Book();
			book.setTitle(bookDto.getTitle());
			book.setPlace(bookDto.getPlace());
			book.setDescription(bookDto.getDescription());
			book.setRate(bookDto.getRate());
			book.setStock(bookDto.getStock());
			book.setImage(bookDto.getImage());
			book.setAuthor(bookDto.getAuthor());
			book.setPublication(bookDto.getPublication());
			book.setReview(bookDto.getReview());
			book.setAbout(bookDto.getAbout());
			book.setType(bookDto.getType());

			return bookRepository.save(book);

		} catch (Exception e) {
			logger.error("Error saving book: {}", bookDto, e);
			throw new RuntimeException("Error saving book", e);
		}
	}

	public boolean existsByTitle(String title) {
		return bookRepository.existsByTitle(title);
	}

	public List<Book> findAllBooks() {
		List<Book> books = new ArrayList<>();
		bookRepository.findAll().forEach(books::add);
		return books;
	}

	public Book updateBook(BookDto bookDto) {
		logger.info("Updating book: {}", bookDto);
		try {
			Optional<Book> optionalBook = bookRepository.findById(bookDto.getBookId().toString());
			if (optionalBook.isPresent()) {
				Book book = optionalBook.get();

				book.setTitle(bookDto.getTitle());
				book.setPlace(bookDto.getPlace());
				book.setDescription(bookDto.getDescription());
				book.setRate(bookDto.getRate());
				book.setStock(bookDto.getStock());
				book.setImage(bookDto.getImage());
				book.setAuthor(bookDto.getAuthor());
				book.setPublication(bookDto.getPublication());
				book.setReview(bookDto.getReview());
				book.setAbout(bookDto.getAbout());
				book.setType(bookDto.getType());

				return bookRepository.save(book);
			} else {
				logger.warn("Book not found with ID: {}", bookDto.getBookId());
				throw new RuntimeException("Book not found with id " + bookDto.getBookId());
			}

		} catch (Exception e) {
			logger.error("Error updating book: {}", bookDto, e);
			throw new RuntimeException("Error updating book", e);
		}

	}

	public BookDto findBookById(@Valid String bookId) {
		return bookRepository.findById(bookId).map(this::mapToBooktDto).orElse(null);

	}

	public BookDto deleteBookById(@Valid Long bookId) {
		logger.info("Deleting book by ID: {}", bookId);
		try {
			Optional<Book> optionalBook = bookRepository.findById(bookId.toString());
			if (optionalBook.isPresent()) {
				Book book = optionalBook.get();
				bookRepository.delete(book);

				return mapToBooktDto(book);
			} else {

				return null;
			}
		} catch (Exception e) {
			logger.error("Error deleting book by ID: {}", bookId, e);
			throw new RuntimeException("Error deleting book", e);
		}
	}

	private BookDto mapToBooktDto(Book book) {
		BookDto bookDto = new BookDto();
		bookDto.setTitle(book.getTitle());
		bookDto.setDescription(book.getDescription());
		bookDto.setPlace(book.getPlace());
		bookDto.setRate(book.getRate());
		bookDto.setStock(book.getStock());
		bookDto.setImage(book.getImage());
		bookDto.setAuthor(book.getAuthor());
		bookDto.setPublication(book.getPublication());
		bookDto.setReview(book.getReview());
		bookDto.setAbout(book.getAbout());
		bookDto.setType(book.getType());

		return bookDto;

	}

}
