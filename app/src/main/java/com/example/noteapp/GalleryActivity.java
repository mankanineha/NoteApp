package com.example.noteapp;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import java.util.List;

public class GalleryActivity extends AppCompatActivity {

    private RecyclerView recyclerNotes;
    private NoteAdapter adapter;
    private List<Note> noteList;
    private DatabaseHelper dbHelper;
    private TextView tvEmpty;
    private TextView tvNoteCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gallery);

        initViews();
        loadNotes();
    }

    private void initViews() {
        // Toolbar setup
        Toolbar toolbar = findViewById(R.id.toolbarGallery);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        tvEmpty = findViewById(R.id.tvEmpty);
        tvNoteCount = findViewById(R.id.tvNoteCount);
        recyclerNotes = findViewById(R.id.recyclerNotes);

        // ── Pinterest-style staggered grid: 2 columns ──
        StaggeredGridLayoutManager layoutManager =
                new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
        layoutManager.setGapStrategy(StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS);
        recyclerNotes.setLayoutManager(layoutManager);
        recyclerNotes.setHasFixedSize(false);
        recyclerNotes.setItemAnimator(null); // Remove default animation flicker for staggered

        dbHelper = new DatabaseHelper(this);
    }

    private void loadNotes() {
        noteList = dbHelper.getAllNotes();

        // Update note count subtitle
        int count = noteList.size();
        tvNoteCount.setText(count + (count == 1 ? " note" : " notes"));

        if (noteList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerNotes.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerNotes.setVisibility(View.VISIBLE);

            adapter = new NoteAdapter(this, noteList);
            adapter.setDeleteListener((note, position) -> showDeleteDialog(note, position));
            recyclerNotes.setAdapter(adapter);
        }
    }

    private void showDeleteDialog(Note note, int position) {
        new AlertDialog.Builder(this, R.style.AlertDialogDark)
                .setTitle("Delete Note")
                .setMessage("Delete \"" + note.getTitle() + "\"?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    dbHelper.deleteNote(note.getId());
                    adapter.removeItem(position);

                    // Update count
                    int count = noteList.size();
                    tvNoteCount.setText(count + (count == 1 ? " note" : " notes"));

                    // Show empty state if no notes left
                    if (count == 0) {
                        tvEmpty.setVisibility(View.VISIBLE);
                        recyclerNotes.setVisibility(View.GONE);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload notes when returning to gallery (e.g. after saving a new note)
        loadNotes();
    }
}
