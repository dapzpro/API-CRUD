package com.example.todolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.todolist.exception.TaskNotFoundException;
import com.example.todolist.model.Task;
import com.example.todolist.repository.TaskRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository repository;

    @InjectMocks
    private TaskService service;

    private Task task;

    @BeforeEach
    void setUp() {
        task = new Task("Estudiar", "Repasar CI/CD", false);
        task.setId(1L);
    }

    @Test
    void findAllSinFiltroDevuelveTodas() {
        when(repository.findAll()).thenReturn(List.of(task));

        assertThat(service.findAll(null)).containsExactly(task);
    }

    @Test
    void findAllConFiltroUsaCompleted() {
        when(repository.findByCompleted(false)).thenReturn(List.of(task));

        assertThat(service.findAll(false)).containsExactly(task);
        verify(repository, never()).findAll();
    }

    @Test
    void findByIdExistenteDevuelveTarea() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        assertThat(service.findById(1L).getTitle()).isEqualTo("Estudiar");
    }

    @Test
    void findByIdInexistenteLanzaExcepcion() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void createIgnoraIdRecibidoYGuarda() {
        Task nueva = new Task("Nueva", null, false);
        nueva.setId(50L);
        when(repository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            assertThat(t.getId()).isNull();
            t.setId(2L);
            return t;
        });

        Task creada = service.create(nueva);

        assertThat(creada.getId()).isEqualTo(2L);
    }

    @Test
    void updateModificaCampos() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));
        when(repository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        Task cambios = new Task("Estudiar mas", "Pipeline listo", true);
        Task actualizada = service.update(1L, cambios);

        assertThat(actualizada.getTitle()).isEqualTo("Estudiar mas");
        assertThat(actualizada.getDescription()).isEqualTo("Pipeline listo");
        assertThat(actualizada.isCompleted()).isTrue();
    }

    @Test
    void updateInexistenteLanzaExcepcion() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, task)).isInstanceOf(TaskNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void deleteExistenteBorra() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        service.delete(1L);

        verify(repository).delete(task);
    }

    @Test
    void deleteInexistenteLanzaExcepcion() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(TaskNotFoundException.class);
    }
}
