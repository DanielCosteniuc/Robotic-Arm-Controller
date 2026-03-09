package com.example.l1.ui.sequences;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.l1.R;
import com.example.l1.database.SecventaSalvata;
import com.example.l1.ui.MainViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;

public class SequencesFragment extends Fragment {

    private MainViewModel viewModel;
    private RecyclerView recyclerView;
    private SequenceAdapter adapter;
    private Button btnSaveCurrentSequence;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_sequences, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        recyclerView = view.findViewById(R.id.recyclerViewSequences);
        btnSaveCurrentSequence = view.findViewById(R.id.btnSaveCurrentSequence);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        adapter = new SequenceAdapter(new SequenceAdapter.OnSequenceClickListener() {
            @Override
            public void onPlayClick(SecventaSalvata secventa) {
                // 1. Verificăm conexiunea
                Boolean isConnected = viewModel.isConnected.getValue();
                if (isConnected == null || !isConnected) {
                    Toast.makeText(getContext(), "Conectează robotul înainte de a rula o secvență!", Toast.LENGTH_SHORT).show();
                    return;
                }

                // 2. Verificăm starea curentă (dacă rulează ceva)
                Integer playingId = viewModel.playingSequenceId.getValue();
                Boolean isPlaying = viewModel.isPlayingLD.getValue();
                boolean currentlyRunning = (isPlaying != null && isPlaying && playingId != null && playingId != -1);

                if (currentlyRunning) {
                    // CAZUL A: Ceva rulează deja
                    if (playingId == secventa.id) {
                        // A.1: Utilizatorul a apăsat pe ACEEAȘI secvență -> STOP
                        viewModel.stopSequence();
                        Toast.makeText(getContext(), "Secvență oprită.", Toast.LENGTH_SHORT).show();
                    } else {
                        // A.2: Utilizatorul a apăsat pe ALTA -> BLOCHEAZĂ
                        Toast.makeText(getContext(), "O secvență rulează deja! Oprește-o pe aceea mai întâi.", Toast.LENGTH_LONG).show();
                    }
                } else {
                    // CAZUL B: Nimic nu rulează -> DESCHIDE DIALOG START
                    showRunDialog(secventa);
                }
            }

            @Override
            public void onDeleteClick(SecventaSalvata secventa) {
                // Nu lăsăm utilizatorul să șteargă o secvență care rulează
                Integer playingId = viewModel.playingSequenceId.getValue();
                Boolean isPlaying = viewModel.isPlayingLD.getValue();

                if (isPlaying != null && isPlaying && playingId != null && playingId == secventa.id) {
                    Toast.makeText(getContext(), "Nu poți șterge o secvență care rulează!", Toast.LENGTH_SHORT).show();
                    return;
                }

                new MaterialAlertDialogBuilder(getContext())
                        .setTitle("Șterge Secvența")
                        .setMessage("Sigur vrei să ștergi '" + secventa.numeSecventa + "'?")
                        .setNegativeButton("Nu", null)
                        .setPositiveButton("Da", (dialog, which) -> {
                            viewModel.stergeSecventa(secventa);
                            Toast.makeText(getContext(), "Secvență ștearsă", Toast.LENGTH_SHORT).show();
                        })
                        .show();
            }
            @Override
            public void onEditClick(SecventaSalvata secventa) {
                showEditSequenceDialog(secventa);
            }
        });



        recyclerView.setAdapter(adapter);

        viewModel.toateSecventeleSalvate.observe(getViewLifecycleOwner(), secvente -> {
            adapter.submitList(secvente);
        });

        viewModel.playingSequenceId.observe(getViewLifecycleOwner(), id -> {
            adapter.setCurrentPlayingId(id != null ? id : -1);
        });

        btnSaveCurrentSequence.setOnClickListener(v -> showSaveSequenceDialog());
    }

    private void showRunDialog(SecventaSalvata secventa) {
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_speed_slider, null);

        Slider speedSlider = dialogView.findViewById(R.id.speedSliderDialog);
        TextView tvSpeed = dialogView.findViewById(R.id.tvSpeedLabelDialog);
        Slider delaySlider = dialogView.findViewById(R.id.delaySliderDialog);
        TextView tvDelay = dialogView.findViewById(R.id.tvDelayLabelDialog);
        CheckBox cbLoop = dialogView.findViewById(R.id.cbLoop);

        speedSlider.addOnChangeListener((slider, value, fromUser) ->
                tvSpeed.setText("Viteză execuție: " + (int)value));

        delaySlider.addOnChangeListener((slider, value, fromUser) ->
                tvDelay.setText("Pauză între cicli: " + (int)value + " sec"));

        int defaultSpeed = viewModel.currentSpeed.getValue() != null ? viewModel.currentSpeed.getValue() : 5;
        speedSlider.setValue(defaultSpeed);
        tvSpeed.setText("Viteză execuție: " + defaultSpeed);

        new MaterialAlertDialogBuilder(getContext())
                .setTitle("Start: " + secventa.numeSecventa)
                .setView(dialogView)
                .setNegativeButton("Anulare", null)
                .setPositiveButton("Rulează", (dialog, which) -> {
                    int vitezaSelectata = (int) speedSlider.getValue();
                    int pauzaSelectata = (int) delaySlider.getValue();
                    boolean isLoop = cbLoop.isChecked();

                    viewModel.ruleazaSecventa(secventa, vitezaSelectata, pauzaSelectata, isLoop);
                })
                .show();
    }

    // --- ADAUGĂ ACEASTĂ FUNCȚIE LA FINALUL FIȘIERULUI SequencesFragment.java ---

    private void showSaveSequenceDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(getContext());
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);

        final android.widget.EditText inputNume = new android.widget.EditText(getContext());
        inputNume.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        inputNume.setHint("Nume secvență (ex: Stivuire)");
        layout.addView(inputNume);

        final android.widget.EditText inputDescriere = new android.widget.EditText(getContext());
        inputDescriere.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        inputDescriere.setHint("Descriere (opțional)");
        inputDescriere.setHeight(200);
        layout.addView(inputDescriere);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(getContext())
                .setTitle("Salvează Secvența Curentă")
                .setMessage("Introdu numele și o scurtă descriere.")
                .setView(layout)
                .setNegativeButton("Anulare", null)
                .setPositiveButton("Salvează", (dialog, which) -> {
                    String nume = inputNume.getText().toString();
                    String descriere = inputDescriere.getText().toString();

                    // Asigură-te că ai această funcție în ViewModel (ar trebui să fie deja)
                    viewModel.salveazaSecventaCurenta(nume, descriere);

                    android.widget.Toast.makeText(getContext(), "Salvată!", android.widget.Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    // --- ADAUGĂ ACEASTĂ FUNCȚIE LA FINALUL FIȘIERULUI SequencesFragment.java ---

    private void showEditSequenceDialog(com.example.l1.database.SecventaSalvata secventaOriginala) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(getContext());
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);

        final android.widget.EditText inputNume = new android.widget.EditText(getContext());
        inputNume.setHint("Nume secvență");
        inputNume.setText(secventaOriginala.numeSecventa);
        layout.addView(inputNume);

        final android.widget.EditText inputDescriere = new android.widget.EditText(getContext());
        inputDescriere.setHint("Descriere");
        inputDescriere.setText(secventaOriginala.descriere);
        layout.addView(inputDescriere);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(getContext())
                .setTitle("Editează Secvența")
                .setView(layout)
                .setNegativeButton("Anulare", null)
                .setPositiveButton("Salvează", (dialog, which) -> {
                    String numeNou = inputNume.getText().toString();
                    String descriereNoua = inputDescriere.getText().toString();

                    if (!numeNou.isEmpty()) {
                        // Salvăm numele vechi ÎNAINTE să creăm obiectul nou
                        String numeVechi = secventaOriginala.numeSecventa;

                        com.example.l1.database.SecventaSalvata secventaDeActualizat = new com.example.l1.database.SecventaSalvata();
                        secventaDeActualizat.id = secventaOriginala.id;
                        secventaDeActualizat.pasi = secventaOriginala.pasi;
                        secventaDeActualizat.numeSecventa = numeNou;
                        secventaDeActualizat.descriere = descriereNoua;

                        // Apelăm funcția NOUĂ care primește și numele vechi
                        viewModel.updateSecventa(secventaDeActualizat, numeVechi);

                        android.widget.Toast.makeText(getContext(), "Actualizat + Istoric sincronizat!", android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}