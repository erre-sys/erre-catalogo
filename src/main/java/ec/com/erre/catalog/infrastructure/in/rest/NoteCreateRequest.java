package ec.com.erre.catalog.infrastructure.in.rest;

import ec.com.erre.catalog.application.NewNote;
import ec.com.erre.catalog.domain.Note;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /notes} (contract: {@code NoteCreate}). Unknown fields are rejected. */
record NoteCreateRequest(
        @NotBlank(message = "{field.required}")
                @Size(max = Note.TITLE_MAX, message = "{note.title.invalid}")
                String title,
        @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{note.body.invalid}")
                @Size(max = Note.BODY_MAX, message = "{note.body.invalid}")
                String body) {

    NewNote toNewNote() {
        return new NewNote(title.strip(), body == null ? null : body.strip());
    }
}
