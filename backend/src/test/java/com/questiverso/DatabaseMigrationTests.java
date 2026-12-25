package com.questiverso;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DatabaseMigrationTests {

	@Autowired
	private JdbcClient jdbc;

	@Test
	void createsAllTablesOnAnEmptyDatabase() {
		Long tables = jdbc.sql("""
				SELECT count(*) FROM information_schema.tables
				WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
				""").query(Long.class).single();

		assertThat(tables).isEqualTo(34);
	}

	@Test
	void seedsTheExploreAreas() {
		assertThat(jdbc.sql("SELECT slug FROM areas").query(String.class).list())
			.containsExactlyInAnyOrder("universo", "materia", "tempo", "mente", "matematica", "historia-ciencia", "astronomia",
					"biologia", "ciencia", "computacao", "cosmologia", "epistemologia", "evolucao", "filosofia", "fisica",
					"historia", "neurociencia", "quimica", "relatividade", "tecnologia");
	}

}
