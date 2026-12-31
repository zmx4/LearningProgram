package com.tick.assessment.internal;

import com.tick.assessment.api.QuestionValidator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionValidatorImplTest {
    private final QuestionValidator validator = new QuestionValidatorImpl();

    @Test
    void resolveKindNormalizesCodeAndKeepsErrorMessage() {
        assertEquals(new QuestionValidator.Kind("single", "单选"), validator.resolveKind(" SINGLE "));
        assertEquals(new QuestionValidator.Kind("multiple", "多选"), validator.resolveKind("multiple"));
        assertEquals(new QuestionValidator.Kind("blank", "填空"), validator.resolveKind("blank"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> validator.resolveKind("essay"));
        assertTrue(error.getMessage().contains("题型只能是"));
    }

    @Test
    void parsesAndNormalizesChoiceContent() {
        QuestionValidator.Kind kind = validator.resolveKind("single");

        QuestionValidator.Content content = validator.parseAndValidate(kind, """
                {"stem":"  HTTP 默认端口？ ","options":[{"key":" A ","text":" 80 "},{"key":"B","text":"443"}],
                 "answer":[" B "],"analysis":"   "}
                """);

        assertEquals("HTTP 默认端口？", content.stem());
        assertEquals(List.of(new QuestionValidator.Option("A", "80"), new QuestionValidator.Option("B", "443")),
                content.options());
        assertEquals(List.of("B"), content.answer());
        assertNull(content.analysis());
    }

    @Test
    void parsesBlankContentWithEmptyOptions() {
        QuestionValidator.Content content = validator.parseAndValidate(validator.resolveKind("blank"), """
                {"stem":"____ 是默认端口","options":null,"answer":["80"],"analysis":"默认 80"}
                """);

        assertEquals(List.of(), content.options());
        assertEquals(List.of("80"), content.answer());
        assertEquals("默认 80", content.analysis());
    }

    @Test
    void rejectsInvalidContentWithReadableMessage() {
        IllegalArgumentException choiceError = assertThrows(IllegalArgumentException.class,
                () -> validator.parseAndValidate(validator.resolveKind("single"),
                        "{\"stem\":\"缺选项\",\"options\":[],\"answer\":[\"A\"]}"));
        assertTrue(choiceError.getMessage().contains("至少需要 2 个选项"));

        IllegalArgumentException blankError = assertThrows(IllegalArgumentException.class,
                () -> validator.parseAndValidate(validator.resolveKind("blank"),
                        "{\"stem\":\"____\",\"options\":[{\"key\":\"A\",\"text\":\"x\"}],\"answer\":[\"x\"]}"));
        assertTrue(blankError.getMessage().contains("填空题不能包含选项"));

        assertThrows(IllegalArgumentException.class,
                () -> validator.parseAndValidate(null, "{\"stem\":\"题干\"}"));
    }

    @Test
    void returnsImmutableCollections() {
        QuestionValidator.Content content = validator.parseAndValidate(validator.resolveKind("multiple"), """
                {"stem":"多选","options":[{"key":"A","text":"1"},{"key":"B","text":"2"}],"answer":["A","B"]}
                """);

        assertThrows(UnsupportedOperationException.class, () -> content.answer().add("C"));
        assertThrows(UnsupportedOperationException.class, () -> content.options().add(new QuestionValidator.Option("C", "3")));
    }
}
