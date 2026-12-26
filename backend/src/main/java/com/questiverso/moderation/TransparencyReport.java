package com.questiverso.moderation;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;

@Service
class TransparencyReport {

	private static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	private static final int MAX_DAYS = 366;

	private final JdbcClient jdbc;

	TransparencyReport(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	Report build(UUID moderatorId, String fromValue, String toValue) {
		boolean moderator = jdbc.sql("SELECT EXISTS (SELECT 1 FROM users WHERE id = :id AND role IN ('moderator', 'admin'))")
			.param("id", moderatorId)
			.query(Boolean.class)
			.single();
		if (!moderator) {
			throw new ForbiddenException("Só a moderação pode fazer isso");
		}
		LocalDate today = LocalDate.now(BRAZIL);
		LocalDate to = parse("to", toValue, today);
		LocalDate from = parse("from", fromValue, to.withDayOfMonth(1));
		if (from.isAfter(to)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "O início precisa vir antes do fim");
		}
		if (from.plusDays(MAX_DAYS).isBefore(to)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "Escolha um período de até um ano");
		}
		List<Row> rows = new ArrayList<>();
		String period = "created_at >= (CAST(:from AS date)::timestamp AT TIME ZONE 'America/Sao_Paulo') "
				+ "AND created_at < ((CAST(:to AS date) + 1)::timestamp AT TIME ZONE 'America/Sao_Paulo')";
		grouped(rows, "Denúncias recebidas", "SELECT reason, count(*) FROM reports WHERE " + period + " GROUP BY reason ORDER BY reason", from, to);
		grouped(rows, "Denúncias encerradas", """
				SELECT status, count(*) FROM reports WHERE status IN ('resolved', 'dismissed') AND %s GROUP BY status ORDER BY status
				""".formatted(period), from, to);
		grouped(rows, "Ações da moderação", "SELECT action, count(*) FROM moderation_actions WHERE " + period
				+ " GROUP BY action ORDER BY action", from, to);
		single(rows, "Proteção de menores", "denúncias prioritárias", """
				SELECT count(*) FROM reports r WHERE %s AND %s
				""".formatted(period.replace("created_at", "r.created_at"), SafetyQueue.PRIORITY), from, to);
		single(rows, "Proteção de menores", "horas até a resposta (mediana)", """
				SELECT coalesce(round(percentile_cont(0.5) WITHIN GROUP (ORDER BY extract(epoch FROM r.resolved_at - r.created_at) / 3600)), 0)::bigint
				FROM reports r WHERE r.resolved_at IS NOT NULL AND %s AND %s
				""".formatted(period.replace("created_at", "r.created_at"), SafetyQueue.PRIORITY), from, to);
		single(rows, "Proteção de menores", "arquivos bloqueados", "SELECT count(*) FROM blocked_files WHERE " + period, from, to);
		single(rows, "Proteção de menores", "contas de adolescentes criadas",
				"SELECT count(*) FROM users WHERE qv_is_minor(birth_date) AND " + period, from, to);
		single(rows, "Proteção de menores", "responsáveis vinculados",
				"SELECT count(*) FROM consent_events WHERE kind = 'linked' AND " + period, from, to);
		return new Report(from, to, rows);
	}

	static String csv(Report report) {
		StringBuilder out = new StringBuilder("secao,item,valor\n");
		report.rows()
			.forEach(row -> out.append(quote(row.section()))
				.append(',')
				.append(quote(row.item()))
				.append(',')
				.append(row.value())
				.append('\n'));
		return out.toString();
	}

	private void grouped(List<Row> rows, String section, String sql, LocalDate from, LocalDate to) {
		jdbc.sql(sql)
			.param("from", from)
			.param("to", to)
			.query((row, number) -> new Row(section, row.getString(1), row.getLong(2)))
			.list()
			.forEach(rows::add);
	}

	private void single(List<Row> rows, String section, String item, String sql, LocalDate from, LocalDate to) {
		rows.add(new Row(section, item, jdbc.sql(sql).param("from", from).param("to", to).query(Long.class).single()));
	}

	private static LocalDate parse(String field, String value, LocalDate fallback) {
		if (value == null || value.isBlank()) {
			return fallback;
		}
		try {
			return LocalDate.parse(value);
		}
		catch (DateTimeParseException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Use uma data no formato AAAA-MM-DD");
		}
	}

	private static String quote(String value) {
		return "\"" + value.replace("\"", "\"\"") + "\"";
	}

	record Report(LocalDate from, LocalDate to, List<Row> rows) {
	}

	record Row(String section, String item, long value) {
	}

}
