package com.shiel.campaignapi.controller;

import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.service.ActivityLogService;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.BookDto;
import com.shiel.campaignapi.entity.Book;
import com.shiel.campaignapi.enums.ProductType;
import com.shiel.campaignapi.service.BookService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/books")
public class BookController {
	private static final Logger logger = LoggerFactory.getLogger(BookController.class);

	@Autowired
	BookService bookService;


	@Autowired
	ActivityLogService activityLog;

	@PostMapping("/add")
	public ResponseEntity<?> addBook(@RequestBody BookDto bookDto) {
		if (bookService.existsByTitle(bookDto.getTitle())) {
			return ResponseEntity.badRequest().body("Error: Title already Exist");
		}
		Book bookid = bookService.saveBook(bookDto);
		activityLog.record(Action.BOOK_ADDED, bookid.getBookId(), bookid.getTitle());
		String message = String.format("Book registered successfully!", bookid);
		return ResponseEntity.ok(message);

	}

	
	@GetMapping("/all")
	public ResponseEntity<?> getAllBook() {
		List<Book> books;
		try {
			books = bookService.findAllBooks();
		} catch (Exception e) {
			logger.error("Error finding books", e);
			// Plain text on purpose: the mobile app's book admin screen crashes on a JSON object here.
			return ResponseEntity.internalServerError().contentType(MediaType.TEXT_PLAIN).body("Books could not be loaded");
		}
		if (books.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Books Found");
		} else {
			return ResponseEntity.ok().body(books);
		}
	}


	@PostMapping("/update/{bookId}")
	public ResponseEntity<?> updateBook(@PathVariable("bookId") Long bookId,
			@Valid @RequestBody BookDto bookDto) {

		if (bookId == null || bookDto == null) {
			return ResponseEntity.badRequest().body("Book Id cannot be null");
		}
		if (!bookId.equals(bookDto.getBookId())) {
			return ResponseEntity.badRequest().body("Invalid Book ID in the request");

		}

		Book updatedBook = bookService.updateBook(bookDto);
		if (updatedBook == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Book Not found");
		} else {
			activityLog.record(Action.BOOK_UPDATED, bookId, updatedBook.getTitle());
			return ResponseEntity.ok().body(updatedBook);
		}

	}

	@DeleteMapping("/delete/{bookId}")
	public ResponseEntity<?> deleteBookById(@PathVariable("bookId") @Valid Long bookId) {

		if (bookId == null) {
			return ResponseEntity.badRequest().body("Book Id cannot be Null");
		}
		BookDto book = bookService.deleteBookById(bookId);
		if (book == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Book not found with ID: " + bookId);
		}
		activityLog.record(Action.BOOK_DELETED, bookId, book.getTitle());
		return ResponseEntity.ok().body("Book deleted successfully");

	}
	
	@GetMapping("{bookId}")
	public ResponseEntity<?> getBookById(@PathVariable("bookId") @Valid String bookId) {
		if (bookId.isBlank()) {
			return ResponseEntity.badRequest().body("Book Id cannot be null");
		}
		BookDto bookDto = bookService.findBookById(bookId);
		if (bookDto == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Book found");
		} else {
			return ResponseEntity.ok().body(bookDto);
		}
	}

	 @GetMapping("/types")
	    public ResponseEntity<List<String>> getAllBookTypes() {
	        List<String> types = Arrays.stream(ProductType.values())
	                                   .map(Enum::name)
	                                   .collect(Collectors.toList());
	        return ResponseEntity.ok(types);
	    }
	 

}
