package com.parsa.player;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class SongAdapter extends RecyclerView.Adapter<SongAdapter.SongViewHolder> {

    public interface OnSongClickListener {
        void onSongClick(int position);
    }

    private final List<Song> songList;
    private final OnSongClickListener listener;
    private int playingPosition = -1;

    public SongAdapter(List<Song> songList, OnSongClickListener listener) {
        this.songList = songList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public SongViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_song, parent, false);
        return new SongViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SongViewHolder holder, int position) {
        Song song = songList.get(position);
        holder.tvTitle.setText(song.getTitle());
        holder.tvArtist.setText(song.getArtist());
        holder.tvDuration.setText(MusicUtils.formatDuration(song.getDuration()));

        if (position == playingPosition) {
            holder.itemView.setAlpha(1f);
            holder.tvTitle.setTextColor(holder.itemView.getResources().getColor(R.color.neon_orange));
        } else {
            holder.itemView.setAlpha(0.92f);
            holder.tvTitle.setTextColor(holder.itemView.getResources().getColor(R.color.white));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onSongClick(position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return songList.size();
    }

    public void setPlayingPosition(int position) {
        int oldPosition = playingPosition;
        playingPosition = position;
        if (oldPosition != -1) notifyItemChanged(oldPosition);
        if (playingPosition != -1) notifyItemChanged(playingPosition);
    }

    static class SongViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvArtist, tvDuration;

        SongViewHolder(View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvSongTitle);
            tvArtist = itemView.findViewById(R.id.tvSongArtist);
            tvDuration = itemView.findViewById(R.id.tvSongDuration);
        }
    }
}
