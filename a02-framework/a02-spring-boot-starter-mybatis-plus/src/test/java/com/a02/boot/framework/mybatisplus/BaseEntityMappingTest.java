package com.a02.boot.framework.mybatisplus;

import com.a02.boot.framework.common.entity.BaseEntity;
import com.a02.boot.framework.mybatisplus.config.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.Getter;
import lombok.Setter;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 通过真实 Mapper 验证建表示例、A02 字段填充和拦截器配合后的行为。 */
class BaseEntityMappingTest {

    @ImportAutoConfiguration({MybatisPlusAutoConfiguration.class,
            com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration.class})
    static class Config {
    }

    @Getter
    @Setter
    @TableName("a02_note")
    static class Note extends BaseEntity {
        @TableId(type = IdType.INPUT)
        private Long id;
        private String title;
    }

    interface NoteMapper extends BaseMapper<Note> {
    }

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private final EmbeddedDatabase db = new EmbeddedDatabaseBuilder()
            .generateUniqueName(true)
            .setType(EmbeddedDatabaseType.H2)
            .addScript("base-entity.sql")
            .build();
    private NoteMapper notes;

    @BeforeEach
    void setUp() {
        context.registerBean(EmbeddedDatabase.class, () -> db);
        context.register(Config.class);
        context.refresh();
        context.getBean(SqlSessionFactory.class).getConfiguration().addMapper(NoteMapper.class);
        notes = context.getBean(SqlSessionTemplate.class).getMapper(NoteMapper.class);

        Note note = new Note();
        note.setId(1L);
        note.setTitle("draft");
        assertEquals(1, notes.insert(note));
    }

    @AfterEach
    void tearDown() {
        context.close();
        db.shutdown();
    }

    @Test
    void insertUsesDatabaseDefaultsAndAuditHandler() {
        Note row = notes.selectById(1L);
        assertNotNull(row);
        assertEquals(0, row.getIsDeleted());
        assertEquals(0, row.getVersion());
        assertEquals("system", row.getCreateBy());
        assertEquals("system", row.getUpdateBy());
        assertNotNull(row.getCreateTime());
        assertEquals(row.getCreateTime(), row.getUpdateTime());
    }

    @Test
    void secondWriterCannotOverwriteANewerVersion() {
        Note first = notes.selectById(1L);
        Note stale = notes.selectById(1L);
        assertNotNull(first);
        assertNotNull(stale);
        first.setTitle("published");
        stale.setTitle("old draft");

        assertEquals(1, notes.updateById(first));
        assertEquals(0, notes.updateById(stale));

        Note saved = notes.selectById(1L);
        assertNotNull(saved);
        assertEquals("published", saved.getTitle());
        assertEquals(1, saved.getVersion());
    }

    @Test
    void logicalDeleteHidesButKeepsTheRow() {
        assertEquals(1, notes.deleteById(1L));
        assertNull(notes.selectById(1L));
        assertEquals(0, notes.deleteById(1L));
        assertEquals(1, new JdbcTemplate(db).queryForObject(
                "SELECT is_deleted FROM a02_note WHERE id = 1", Integer.class));
    }
}
