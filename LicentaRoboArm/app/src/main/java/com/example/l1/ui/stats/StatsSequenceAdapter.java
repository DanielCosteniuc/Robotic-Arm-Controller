package com.example.l1.ui.stats;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.l1.R;
import com.example.l1.database.StatsBySequence;
import java.util.ArrayList;
import java.util.List;

public class StatsSequenceAdapter extends RecyclerView.Adapter<StatsSequenceAdapter.ViewHolder> {

    private List<StatsBySequence> dataList = new ArrayList<>();
    private int maxCount = 1;

    public void setData(List<StatsBySequence> newData) {
        this.dataList = newData;
        // Calculam maximul pentru a scala bara de progres
        maxCount = 0;
        for (StatsBySequence s : newData) {
            if (s.count > maxCount) maxCount = s.count;
        }
        if (maxCount == 0) maxCount = 1;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stat_secventa, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StatsBySequence item = dataList.get(position);

        // Setăm numele
        holder.tvName.setText(item.nume != null ? item.nume : "Manual / Necunoscut");

        // --- MODIFICARE: Setăm descrierea ---
        if (item.descriere != null && !item.descriere.isEmpty()) {
            holder.tvDesc.setText(item.descriere);
            holder.tvDesc.setVisibility(View.VISIBLE);
        } else {
            holder.tvDesc.setVisibility(View.GONE);
        }
        // ------------------------------------

        holder.tvCount.setText(item.count + " rulări");

        int progress = (int) ((item.count / (float) maxCount) * 100);
        holder.progressBar.setProgress(progress);
    }

    @Override
    public int getItemCount() {
        return dataList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvCount, tvDesc; // <--- Adaugă tvDesc
        ProgressBar progressBar;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvStatName);
            tvDesc = itemView.findViewById(R.id.tvStatDesc); // <--- Găsește elementul
            tvCount = itemView.findViewById(R.id.tvStatCount);
            progressBar = itemView.findViewById(R.id.progressBarStat);
        }
    }
}