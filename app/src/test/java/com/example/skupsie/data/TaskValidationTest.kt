package com.example.skupsie.data
import org.junit.Assert.*
import org.junit.Test
class TaskValidationTest {
    @Test fun rejectsEmptyNameAndNonPositiveOrInvalidMinutes() {
        for (minutes in listOf("", "0", "-1", "abc", "1.5", "9999999999999")) {
            val errors = validateTask(TaskInput(" ", "", minutes, TaskStatus.TODO))
            assertNotNull(errors.name); assertNotNull(errors.minutes); assertFalse(errors.valid)
        }
    }
    @Test fun taskDurationMatchesTimerLimits() {
        val task = TaskInput("Nauka", "", "1440", TaskStatus.TODO)
        assertTrue(validateTask(task).valid)
        assertFalse(validateTask(task.copy(minutes = "1441")).valid)
    }
    @Test fun acceptsPositiveMinutesAndName() {
        assertTrue(validateTask(TaskInput(" Nauka ", "", "25", TaskStatus.ACTIVE)).valid)
    }
}
