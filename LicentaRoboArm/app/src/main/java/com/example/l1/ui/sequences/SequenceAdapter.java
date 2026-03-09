package com.example.l1.ui.sequences;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.l1.R;
import com.example.l1.database.SecventaSalvata;

public class SequenceAdapter extends ListAdapter<SecventaSalvata, SequenceAdapter.SequenceViewHolder> {

    // Interfață pentru comunicare cu Fragmentul
    public interface OnSequenceClickListener {
        void onPlayClick(SecventaSalvata secventa);
        void onDeleteClick(SecventaSalvata secventa);
        void onEditClick(SecventaSalvata secventa); // <--- LINIE NOUĂ
    }

    private final OnSequenceClickListener listener;
    private int currentPlayingId = -1; // ID-ul secvenței care rulează (pentru a schimba iconița)

    public SequenceAdapter(OnSequenceClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    // Metodă apelată din Fragment când se schimbă starea de redare
    public void setCurrentPlayingId(int id) {
        if (currentPlayingId != id) {
            currentPlayingId = id;
            notifyDataSetChanged(); // Actualizăm lista pentru a schimba iconițele Play/Stop
        }
    }

    @NonNull
    @Override
    public SequenceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_secventa, parent, false);
        return new SequenceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SequenceViewHolder holder, int position) {
        SecventaSalvata secventa = getItem(position);
        holder.bind(secventa);
    }

    class SequenceViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        TextView tvDescription; // Variabila pentru descriere
        ImageButton btnPlaySaved, btnDeleteSaved;

        private final ImageButton btnEditSaved;
        public SequenceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvSequenceName);
            tvDescription = itemView.findViewById(R.id.tvSequenceDescription); // Conectare cu XML
            btnPlaySaved = itemView.findViewById(R.id.btnPlaySaved);
            btnDeleteSaved = itemView.findViewById(R.id.btnDeleteSaved);
            btnEditSaved = itemView.findViewById(R.id.btnEditSaved);
        }

        public void bind(SecventaSalvata secventa) {
            // Setăm numele
            tvName.setText(secventa.numeSecventa);

            // LOGICA DESCRIERE: Afișăm doar dacă există text
            if (secventa.descriere != null && !secventa.descriere.trim().isEmpty()) {
                tvDescription.setText(secventa.descriere);
                tvDescription.setVisibility(View.VISIBLE);
            } else {
                tvDescription.setVisibility(View.GONE); // Ascundem spațiul dacă nu e descriere
            }

            // Logică Buton Play/Stop
            if (secventa.id == currentPlayingId) {
                // Rulează acum -> Arată STOP (Roșu)
                btnPlaySaved.setImageResource(R.drawable.ic_media_stop);
                btnPlaySaved.setImageTintList(ContextCompat.getColorStateList(itemView.getContext(), R.color.accent_red));
            } else {
                // Nu rulează -> Arată PLAY (Verde)
                btnPlaySaved.setImageResource(R.drawable.ic_play_arrow);
                btnPlaySaved.setImageTintList(ContextCompat.getColorStateList(itemView.getContext(), R.color.accent_green));
            }

            // Click Listeners
            btnPlaySaved.setOnClickListener(v -> listener.onPlayClick(secventa));
            btnDeleteSaved.setOnClickListener(v -> listener.onDeleteClick(secventa));
            btnEditSaved.setOnClickListener(v -> listener.onEditClick(secventa));
        }
    }

    // Comparator pentru performanța listei
    private static final DiffUtil.ItemCallback<SecventaSalvata> DIFF_CALLBACK = new DiffUtil.ItemCallback<SecventaSalvata>() {
        @Override
        public boolean areItemsTheSame(@NonNull SecventaSalvata oldItem, @NonNull SecventaSalvata newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull SecventaSalvata oldItem, @NonNull SecventaSalvata newItem) {
            // Verificăm și descrierea acum
            boolean descriereAceeasi = (oldItem.descriere == null && newItem.descriere == null) ||
                    (oldItem.descriere != null && oldItem.descriere.equals(newItem.descriere));

            return oldItem.numeSecventa.equals(newItem.numeSecventa) &&
                    descriereAceeasi &&
                    oldItem.pasi.equals(newItem.pasi);
        }
    };
}