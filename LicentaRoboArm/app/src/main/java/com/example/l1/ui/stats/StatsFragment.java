package com.example.l1.ui.stats;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.l1.R;
import com.example.l1.database.StatsBySequence;
import com.example.l1.ui.MainViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StatsFragment extends Fragment {

    // Elemente UI
    private TextView tvTotalRuns, tvTopSequence, tvPeriodLabel;
    private RecyclerView recyclerStats;
    private MaterialButton btnSelectDate, btnExportCsv;

    // Adaptor și ViewModel
    private StatsSequenceAdapter adapter;
    private MainViewModel viewModel;

    // Executor pentru salvarea fișierului (pe fundal)
    private ExecutorService executorService = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    // Variabilă pentru datele Live
    private LiveData<List<StatsBySequence>> liveStatsData;

    // Intervalul de timp selectat
    private long startDate;
    private long endDate;

    private final SimpleDateFormat displayDateFormat = new SimpleDateFormat("dd MMM", Locale.getDefault());

    // Launcher pentru salvarea fișierului CSV
    private final ActivityResultLauncher<Intent> saveCsvLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    writeCsvToUri(result.getData().getData());
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Obținem ViewModel-ul partajat (același din toată aplicația)
        viewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        // 2. Inițializare View-uri
        tvTotalRuns = view.findViewById(R.id.tvTotalRuns);
        tvTopSequence = view.findViewById(R.id.tvTopSequence);
        tvPeriodLabel = view.findViewById(R.id.tvPeriodLabel);
        btnSelectDate = view.findViewById(R.id.btnSelectDate);
        btnExportCsv = view.findViewById(R.id.btnExportCsv);
        recyclerStats = view.findViewById(R.id.recyclerStats);

        // 3. Configurare Listă (RecyclerView)
        recyclerStats.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new StatsSequenceAdapter();
        recyclerStats.setAdapter(adapter);

        // 4. Configurare Perioadă Inițială (Ultima Săptămână)
        setupInitialDateRange();

        // 5. Pornire Ascultare Live
        refreshData();

        // 6. Listeneri Butoane
        btnSelectDate.setOnClickListener(v -> showDatePicker());
        btnExportCsv.setOnClickListener(v -> initiateExport());
    }

    private void setupInitialDateRange() {
        Calendar cal = Calendar.getInstance();

        // IMPORTANT: Setăm sfârșitul perioadei la ultima secundă a zilei (23:59:59)
        // Astfel, datele noi care intră "acum" sunt incluse
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        endDate = cal.getTimeInMillis();

        // Start: Acum 7 zile, ora 00:00:00
        cal.add(Calendar.DAY_OF_YEAR, -7);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        startDate = cal.getTimeInMillis();
    }

    private void showDatePicker() {
        // Preselectăm perioada curentă
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText("Selectează Perioada")
                .setSelection(new Pair<>(startDate, endDate))
                .build();

        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection.first != null && selection.second != null) {
                // Ajustăm Start-ul la ora 00:00:00
                Calendar startCal = Calendar.getInstance();
                startCal.setTimeInMillis(selection.first);
                startCal.set(Calendar.HOUR_OF_DAY, 0);
                startCal.set(Calendar.MINUTE, 0);
                startCal.set(Calendar.SECOND, 0);
                startDate = startCal.getTimeInMillis();

                // Ajustăm End-ul la ora 23:59:59 (pentru a prinde toată ziua selectată)
                Calendar endCal = Calendar.getInstance();
                endCal.setTimeInMillis(selection.second);
                endCal.set(Calendar.HOUR_OF_DAY, 23);
                endCal.set(Calendar.MINUTE, 59);
                endCal.set(Calendar.SECOND, 59);
                endDate = endCal.getTimeInMillis();

                // Reîncărcăm datele (Live)
                refreshData();
            }
        });

        picker.show(getParentFragmentManager(), "DATE_PICKER");
    }

    // === INIMA ACTUALIZĂRII LIVE ===
    private void refreshData() {
        String rangeText = displayDateFormat.format(new Date(startDate)) + " - " + displayDateFormat.format(new Date(endDate));
        tvPeriodLabel.setText("Perioada: " + rangeText);

        // Dacă avem deja un observator activ, îl oprim (ca să nu se dubleze)
        if (liveStatsData != null) {
            liveStatsData.removeObservers(getViewLifecycleOwner());
        }

        // Cerem datele prin ViewModel (care are conexiunea activă la DB)
        liveStatsData = viewModel.getLiveStats(startDate, endDate);

        // Observăm modificările. Codul de mai jos se execută AUTOMAT când se schimbă ceva în DB.
        liveStatsData.observe(getViewLifecycleOwner(), stats -> {
            int total = 0;
            String topName = "-";

            if (stats != null && !stats.isEmpty()) {
                topName = stats.get(0).nume;
                for (StatsBySequence s : stats) total += s.count;
            }

            tvTotalRuns.setText(String.valueOf(total));
            tvTopSequence.setText(topName);
            adapter.setData(stats);
        });
    }

    private void initiateExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "Statistici_Robot_" + System.currentTimeMillis() + ".csv");
        saveCsvLauncher.launch(intent);
    }

    private void writeCsvToUri(Uri uri) {
        executorService.execute(() -> {
            try {
                // --- LINII NOI: Definim variabilele de timp și obținem lista 'stats' ---
                // (Dacă ai variabile globale pentru dată, ex: startDate, endDate, folosește-le aici în loc de 0 și currentTime)
                long startExport = 0;
                long endExport = System.currentTimeMillis();

                // NOTĂ: Asigură-te că startDate/endDate sunt vizibile aici.
                // Dacă le ai definite în clasă, șterge liniile de mai sus și folosește-le direct pe acelea.

                // Obținem lista efectivă din baza de date
                List<com.example.l1.database.StatsBySequence> stats = viewModel.getStatsForExport(startExport, endExport);
                // -----------------------------------------------------------------------

                StringBuilder sb = new StringBuilder();

                // HEADER
                sb.append("Nume Secventa;Numar Executii;Descriere\n");

                for (com.example.l1.database.StatsBySequence item : stats) {
                    // 1. Procesare Nume
                    String nume = item.nume;
                    if (nume == null || nume.isEmpty()) nume = "Manual";
                    nume = nume.replace(";", " ").replace("\n", " ");

                    // 2. Procesare Descriere
                    String descriere = item.descriere;
                    if (descriere == null) descriere = "";
                    descriere = descriere.replace(";", " ").replace("\n", " ");

                    // 3. Scriere rând
                    sb.append(nume).append(";");
                    sb.append(item.count).append(";");
                    sb.append(descriere).append("\n");
                }

                // ... restul codului pentru scriere fișier ...
                try (OutputStream os = requireContext().getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(new byte[]{(byte)0xEF, (byte)0xBB, (byte)0xBF});
                        os.write(sb.toString().getBytes());
                    }
                }

                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(getContext(), "Export reușit!", Toast.LENGTH_LONG).show()
                );

            } catch (Exception e) {
                Log.e("StatsFragment", "Eroare export", e);
            }
        });
    }
}