package com.example.refind;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Fills item_report.xml rows for any list of items. */
public class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.VH> {

    public interface OnItemClick { void onClick(Item item); }

    private final List<Item> items = new ArrayList<>();
    private final OnItemClick listener;
    private Set<String> unreadIds = Collections.emptySet();   // reports that show a red dot

    public ItemAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void submit(List<Item> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    /** Reports with something new (a claim to review / a decision): they get a red dot. */
    public void setUnread(Set<String> ids) {
        unreadIds = ids == null ? Collections.<String>emptySet() : ids;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        h.tvName.setText(item.getName());
        h.tvMeta.setText(item.getLocation() + "  ·  " + item.getTimeAgo());
        UiHelper.styleBadge(h.tvBadge, item);
        h.dotNew.setVisibility(unreadIds.contains(item.getId()) ? View.VISIBLE : View.GONE);
        UiHelper.styleIcon(h.iconBox, h.ivIcon, item);

        if (item.getPhotoUrl() != null) {
            // Photo hosted on ImgBB: Glide downloads it in the background and caches it
            Glide.with(h.ivPhoto).load(item.getPhotoUrl()).centerCrop().into(h.ivPhoto);
            h.ivPhoto.setVisibility(View.VISIBLE);
            h.ivIcon.setVisibility(View.GONE);
        } else {
            Glide.with(h.ivPhoto).clear(h.ivPhoto);
            h.ivPhoto.setVisibility(View.GONE);
            h.ivIcon.setVisibility(View.VISIBLE);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final View iconBox;
        final ImageView ivIcon, ivPhoto;
        final TextView tvName, tvMeta, tvBadge;
        final View dotNew;

        VH(@NonNull View v) {
            super(v);
            iconBox = v.findViewById(R.id.iconBox);
            ivIcon = v.findViewById(R.id.ivIcon);
            ivPhoto = v.findViewById(R.id.ivPhoto);
            tvName = v.findViewById(R.id.tvName);
            tvMeta = v.findViewById(R.id.tvMeta);
            tvBadge = v.findViewById(R.id.tvBadge);
            dotNew = v.findViewById(R.id.dotNew);
        }
    }
}