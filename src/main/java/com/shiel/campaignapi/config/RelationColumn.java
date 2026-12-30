package com.shiel.campaignapi.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Older databases keep dependent.relation as a fixed list of words, which refuses OTHER. Hibernate never changes the
 * type of a column that exists, so this does it once.
 */
@Component
public class RelationColumn implements ApplicationRunner {
	private final JdbcTemplate jdbc;

	public RelationColumn(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void run(ApplicationArguments args) {
		Integer lists = jdbc.queryForObject("select count(*) from information_schema.columns where table_schema = database()"
				+ " and table_name = 'dependent' and column_name = 'relation' and data_type = 'enum'", Integer.class);
		if (lists != null && lists > 0) {
			jdbc.execute("alter table dependent modify relation varchar(20) not null");
		}
	}
}
