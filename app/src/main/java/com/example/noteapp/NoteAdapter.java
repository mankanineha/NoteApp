package com.example.noteapp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.List;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteViewHolder> {

    private final List<Note> noteList;
    private final Context context;
    private OnNoteDeleteListener deleteListener;

    public interface OnNoteDeleteListener {
        void onDelete(Note note, int position);
    }

    public NoteAdapter(Context context, List<Note> noteList) {
        this.context = context;
        this.noteList = noteList;
    }

    public void setDeleteListener(OnNoteDeleteListener listener) {
        this.deleteListener = listener;
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        Note note = noteList.get(position);

        // Title
        holder.tvTitle.setText(note.getTitle());

        // Date
        holder.tvDate.setText(note.getDate());

        // Priority badge
        holder.tvPriority.setText(note.getPriority());
        setPriorityBadgeColor(holder.tvPriority, note.getPriority());

        // Thumbnail image
        String imagePath = note.getImagePath();
        if (imagePath != null && !imagePath.isEmpty()) {
            File imgFile = new File(imagePath);
            if (imgFile.exists()) {
                Bitmap bitmap = decodeSampledBitmap(imagePath, 300, 200);
                if (bitmap != null) {
                    holder.ivThumbnail.setImageBitmap(bitmap);
                } else {
                    holder.ivThumbnail.setImageResource(R.drawable.ic_image_placeholder);
                }
            } else {
                holder.ivThumbnail.setImageResource(R.drawable.ic_image_placeholder);
            }
        } else {
            holder.ivThumbnail.setImageResource(R.drawable.ic_image_placeholder);
        }

        // Long-press to delete
        holder.itemView.setOnLongClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(note, holder.getAdapterPosition());
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return noteList.size();
    }

    public void removeItem(int position) {
        noteList.remove(position);
        notifyItemRemoved(position);
        notifyItemRangeChanged(position, noteList.size());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Priority Badge Color
    // ─────────────────────────────────────────────────────────────────────────

    private void setPriorityBadgeColor(TextView badge, String priority) {
        int colorRes;
        switch (priority.toLowerCase()) {
            case "low":
                colorRes = R.color.priority_low;
                break;
            case "medium":
                colorRes = R.color.priority_medium;
                break;
            case "high":
                colorRes = R.color.priority_high;
                break;
            case "critical":
                colorRes = R.color.priority_critical;
                break;
            default:
                colorRes = R.color.accent_purple;
                break;
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(40f);
        bg.setColor(ContextCompat.getColor(context, colorRes));
        badge.setBackground(bg);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Image Utility
    // ─────────────────────────────────────────────────────────────────────────

    private Bitmap decodeSampledBitmap(String filePath, int reqWidth, int reqHeight) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(filePath, options);
        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(filePath, options);
    }

    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ViewHolder
    // ─────────────────────────────────────────────────────────────────────────

    static class NoteViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumbnail;
        TextView tvTitle;
        TextView tvDate;
        TextView tvPriority;

        NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.ivNoteThumbnail);
            tvTitle = itemView.findViewById(R.id.tvNoteTitle);
            tvDate = itemView.findViewById(R.id.tvNoteDate);
            tvPriority = itemView.findViewById(R.id.tvPriorityBadge);
        }
    }
}
