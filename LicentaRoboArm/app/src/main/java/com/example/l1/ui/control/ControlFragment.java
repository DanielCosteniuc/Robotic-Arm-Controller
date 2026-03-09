package com.example.l1.ui.control;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.l1.R;
import com.example.l1.RoboArmView;
import com.example.l1.ui.MainViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.List;

public class ControlFragment extends Fragment {

    private MainViewModel viewModel;

    // Componente UI
    private TextView tvConnectionStatus, tvBaseAngle, tvArmAngle, tvSpeedLabel;
    private ImageButton btnPlayPause, btnClearSequence;
    private MaterialButton btnReset, btnConnectDisconnect, btnMagnet, btnAddStep, btnBanda, btnSensor;
    private Slider seekBarSpeed;
    private ListView stepsListView;

    // Joystick-uri
    private JoystickView joystickArm;
    private JoystickView joystickBase;

    // Vizualizare
    private ImageView ivBandaGif;
    private RoboArmView roboArmView;

    private AlertDialog scanDialog = null;

    private String currentArmCommand = "";
    private String currentBaseCommand = "";

    // HANDLERE MUTATE LA NIVEL DE CLASĂ
    private final Handler bleStopHandlerArm = new Handler(Looper.getMainLooper());
    private final Handler bleStopHandlerBase = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_control, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        initializeViews(view);
        setupListeners();
        setupObservers();

        Boolean isConnected = viewModel.isConnected.getValue();
        updateUIState(isConnected != null && isConnected);
    }

    private void initializeViews(View view) {
        tvConnectionStatus = view.findViewById(R.id.tvConnectionStatus);

        joystickArm = view.findViewById(R.id.joystickArm);
        joystickBase = view.findViewById(R.id.joystickBase);

        joystickArm.setAllowedAxis(JoystickView.AXIS_Y);
        joystickBase.setAllowedAxis(JoystickView.AXIS_X);

        btnReset = view.findViewById(R.id.btnReset);
        btnConnectDisconnect = view.findViewById(R.id.btnConnectDisconnect);

        tvBaseAngle = view.findViewById(R.id.tvBaseAngle);
        tvArmAngle = view.findViewById(R.id.tvArmAngle);
        tvSpeedLabel = view.findViewById(R.id.tvSpeedLabel);

        seekBarSpeed = view.findViewById(R.id.seekBarSpeed);

        btnMagnet = view.findViewById(R.id.btnMagnet);
        btnBanda = view.findViewById(R.id.btnBanda);
        btnAddStep = view.findViewById(R.id.btnAddStep);
        btnPlayPause = view.findViewById(R.id.btnPlayPause);
        btnClearSequence = view.findViewById(R.id.btnClearSequence);

        stepsListView = view.findViewById(R.id.stepsListView);

        ivBandaGif = view.findViewById(R.id.ivBandaGif);
        roboArmView = view.findViewById(R.id.roboArmView);
        btnSensor = view.findViewById(R.id.btnSensor);
    }

    private void setupObservers() {
        viewModel.isConnected.observe(getViewLifecycleOwner(), connected -> {
            updateUIState(connected);

            if (connected) {
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (seekBarSpeed != null) {
                        int currentSpeed = (int) seekBarSpeed.getValue();
                        viewModel.sendCommand("SPEED:" + currentSpeed, false);
                    }
                }, 600);
            }
        });

        viewModel.statusText.observe(getViewLifecycleOwner(), status -> {
            tvConnectionStatus.setText(status);
        });

        viewModel.currentBaza.observe(getViewLifecycleOwner(), baza -> {
            tvBaseAngle.setText("Bază: " + baza + "°");
            updateHologram();
        });

        viewModel.currentBrat.observe(getViewLifecycleOwner(), brat -> {
            tvArmAngle.setText("Braț: " + brat + "°");
            updateHologram();
        });

        viewModel.currentSpeed.observe(getViewLifecycleOwner(), speed -> {
            tvSpeedLabel.setText("Viteză mișcare: " + speed);
            if (seekBarSpeed.getValue() != speed) seekBarSpeed.setValue(speed);
        });

        viewModel.isMagnetOn.observe(getViewLifecycleOwner(), isOn -> {
            if (isOn) {
                btnMagnet.setText("MAGNET ON");
                btnMagnet.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
                btnMagnet.setStrokeColorResource(R.color.accent_green);
            } else {
                btnMagnet.setText("MAGNET");
                btnMagnet.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_red));
                btnMagnet.setStrokeColorResource(R.color.accent_red);
            }
            updateHologram();
        });

        viewModel.isBeltRunning.observe(getViewLifecycleOwner(), isRunning -> {
            if (isRunning) {
                btnBanda.setText("BANDA ON");
                btnBanda.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
                btnBanda.setStrokeColorResource(R.color.accent_green);
                if (ivBandaGif != null) {
                    ivBandaGif.setVisibility(View.VISIBLE);
                    Glide.with(this).asGif().load(R.drawable.anim_banda).into(ivBandaGif);
                }
            } else {
                btnBanda.setText("BANDA");
                btnBanda.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
                btnBanda.setStrokeColorResource(R.color.text_secondary);
                if (ivBandaGif != null) {
                    ivBandaGif.setVisibility(View.INVISIBLE);
                    Glide.with(this).clear(ivBandaGif);
                }
            }
        });

        viewModel.isPlayingLD.observe(getViewLifecycleOwner(), isPlaying -> {
            if (isPlaying) {
                // ANULĂM ORICE COMANDĂ DE STOP REZIDUALĂ DE LA JOYSTICK-URI CÂND PORNEȘTE SECVENȚA
                bleStopHandlerArm.removeCallbacksAndMessages(null);
                bleStopHandlerBase.removeCallbacksAndMessages(null);

                btnPlayPause.setImageResource(R.drawable.ic_media_stop);
                btnPlayPause.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.accent_red));
                setManualControlsEnabled(false);
                btnPlayPause.setEnabled(true);
                btnPlayPause.setAlpha(1.0f);
            } else {
                btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                btnPlayPause.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.accent_green));
                Boolean isConnected = viewModel.isConnected.getValue();
                setManualControlsEnabled(isConnected != null && isConnected);
            }
        });

        viewModel.stepLogList.observe(getViewLifecycleOwner(), steps -> {
            StepsAdapter adapter = new StepsAdapter(requireContext(), steps);
            stepsListView.setAdapter(adapter);
            if (!steps.isEmpty()) {
                stepsListView.setSelection(adapter.getCount() - 1);
            }
        });

        viewModel.getScanCompleteEvent().observe(getViewLifecycleOwner(), devices -> {
            if (scanDialog != null && scanDialog.isShowing()) scanDialog.dismiss();
            if (devices == null || devices.isEmpty()) {
                Toast.makeText(requireContext(), "Niciun dispozitiv găsit", Toast.LENGTH_SHORT).show();
            } else {
                scanDialog = showDeviceSelectionDialog(devices);
                scanDialog.show();
            }
        });

        viewModel.isSensorModeActive.observe(getViewLifecycleOwner(), isActive -> {
            if (isActive) {
                btnSensor.setText("SENZOR: ON");
                btnSensor.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_blue));
                btnSensor.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            } else {
                btnSensor.setText("SENZOR: OFF");
                btnSensor.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.app_background));
                btnSensor.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            }
        });

        viewModel.getMagnetState().observe(getViewLifecycleOwner(), isOn -> {
            if (roboArmView != null) roboArmView.setMagnetOn(isOn);
        });
    }

    private void updateHologram() {
        if (roboArmView == null || viewModel == null) return;
        Integer baza = viewModel.currentBaza.getValue();
        Integer brat = viewModel.currentBrat.getValue();
        Boolean magnet = viewModel.getMagnetState().getValue();

        int b = baza != null ? baza : 90;
        int a = brat != null ? brat : 90;
        boolean m = magnet != null ? magnet : false;

        roboArmView.setAngles(b, a);
        roboArmView.setMagnetOn(m);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupListeners() {

        joystickArm.setJoystickListener(new JoystickView.JoystickListener() {
            @Override
            public void onJoystickMoved(float xPercent, float yPercent) {
                String newCommand = "";
                if (yPercent < -0.2f) {
                    newCommand = "MOVE_START:ARM_DOWN";
                } else if (yPercent > 0.2f) {
                    newCommand = "MOVE_START:ARM_UP";
                }

                if (!newCommand.isEmpty()) {
                    bleStopHandlerArm.removeCallbacksAndMessages(null);
                    if (!newCommand.equals(currentArmCommand)) {
                        viewModel.sendCommand(newCommand, false);
                        currentArmCommand = newCommand;
                    }
                } else {
                    if (!currentArmCommand.isEmpty()) {
                        bleStopHandlerArm.removeCallbacksAndMessages(null);
                        bleStopHandlerArm.postDelayed(() -> {
                            viewModel.sendCommand("MOVE_STOP:ARM", false);
                            currentArmCommand = "";
                        }, 50);
                    }
                }
            }

            @Override
            public void onJoystickReleased() {
                // PROTECȚIE: Oprim STOP-urile din a pleca dacă rulează secvența
                if (Boolean.TRUE.equals(viewModel.isPlayingLD.getValue())) return;

                bleStopHandlerArm.removeCallbacksAndMessages(null);
                currentArmCommand = "";

                bleStopHandlerArm.postDelayed(() -> {
                    viewModel.sendCommand("MOVE_STOP:ARM", false);
                }, 80);

                bleStopHandlerArm.postDelayed(() -> {
                    viewModel.sendCommand("MOVE_STOP:ARM", false);
                }, 200);
            }
        });

        joystickBase.setJoystickListener(new JoystickView.JoystickListener() {
            @Override
            public void onJoystickMoved(float xPercent, float yPercent) {
                String newCommand = "";
                if (xPercent < -0.2f) {
                    newCommand = "MOVE_START:BASE_LEFT";
                } else if (xPercent > 0.2f) {
                    newCommand = "MOVE_START:BASE_RIGHT";
                }

                if (!newCommand.isEmpty()) {
                    bleStopHandlerBase.removeCallbacksAndMessages(null);
                    if (!newCommand.equals(currentBaseCommand)) {
                        viewModel.sendCommand(newCommand, false);
                        currentBaseCommand = newCommand;
                    }
                } else {
                    if (!currentBaseCommand.isEmpty()) {
                        bleStopHandlerBase.removeCallbacksAndMessages(null);
                        bleStopHandlerBase.postDelayed(() -> {
                            viewModel.sendCommand("MOVE_STOP:BASE", false);
                            currentBaseCommand = "";
                        }, 50);
                    }
                }
            }

            @Override
            public void onJoystickReleased() {
                // PROTECȚIE: Oprim STOP-urile din a pleca dacă rulează secvența
                if (Boolean.TRUE.equals(viewModel.isPlayingLD.getValue())) return;

                bleStopHandlerBase.removeCallbacksAndMessages(null);
                currentBaseCommand = "";

                bleStopHandlerBase.postDelayed(() -> {
                    viewModel.sendCommand("MOVE_STOP:BASE", false);
                }, 80);

                bleStopHandlerBase.postDelayed(() -> {
                    viewModel.sendCommand("MOVE_STOP:BASE", false);
                }, 200);
            }
        });

        btnReset.setOnClickListener(v -> viewModel.sendCommand("RESET", true));

        btnConnectDisconnect.setOnClickListener(v -> {
            if (Boolean.TRUE.equals(viewModel.isConnected.getValue())) {
                viewModel.disconnectFromDevice();
            } else {
                if (!isLocationEnabled()) {
                    showLocationDialog();
                } else {
                    viewModel.startScan();
                }
            }
        });

        btnMagnet.setOnClickListener(v -> viewModel.toggleMagnet());
        btnBanda.setOnClickListener(v -> viewModel.toggleBanda());

        seekBarSpeed.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                tvSpeedLabel.setText("Viteză mișcare: " + (int) value);
                viewModel.sendCommand("SPEED:" + (int)value, false);
            }
        });

        btnAddStep.setOnClickListener(v -> viewModel.addStep());
        btnClearSequence.setOnClickListener(v -> viewModel.clearCurrentSequence());

        btnPlayPause.setOnClickListener(v -> {
            Boolean isPlaying = viewModel.isPlayingLD.getValue();
            if (isPlaying != null && isPlaying) {
                viewModel.stopSequence();
                Toast.makeText(getContext(), "Secvență oprită.", Toast.LENGTH_SHORT).show();
                return;
            }
            ArrayList<String> log = viewModel.stepLogList.getValue();
            if (log == null || log.isEmpty()) {
                Toast.makeText(getContext(), "Adaugă pași înainte de a rula!", Toast.LENGTH_SHORT).show();
                return;
            }
            showRunDialog();
        });

        stepsListView.setOnTouchListener((v, event) -> {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true);
            else if (action == MotionEvent.ACTION_UP) v.getParent().requestDisallowInterceptTouchEvent(false);
            v.onTouchEvent(event);
            return true;
        });

        if (btnSensor != null) {
            btnSensor.setOnClickListener(v -> viewModel.toggleSensorMode());
        }
    }

    private boolean isLocationEnabled() {
        LocationManager locationManager = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        boolean gps_enabled = false;
        boolean network_enabled = false;
        try { gps_enabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (Exception ex) {}
        try { network_enabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER); } catch (Exception ex) {}
        return gps_enabled || network_enabled;
    }

    private void showLocationDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Locație Dezactivată")
                .setMessage("Pentru a scana dispozitive Bluetooth, Android necesită activarea locației (GPS).")
                .setPositiveButton("Setări", (dialog, param) -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                .setNegativeButton("Anulează", null)
                .show();
    }

    private void showRunDialog() {
        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_speed_slider, null);
        Slider speedSlider = dialogView.findViewById(R.id.speedSliderDialog);
        TextView tvSpeed = dialogView.findViewById(R.id.tvSpeedLabelDialog);
        Slider delaySlider = dialogView.findViewById(R.id.delaySliderDialog);
        TextView tvDelay = dialogView.findViewById(R.id.tvDelayLabelDialog);
        CheckBox cbLoop = dialogView.findViewById(R.id.cbLoop);

        speedSlider.addOnChangeListener((slider, value, fromUser) -> tvSpeed.setText("Viteză execuție: " + (int)value));
        delaySlider.addOnChangeListener((slider, value, fromUser) -> tvDelay.setText("Pauză între cicli: " + (int)value + " sec"));

        int defaultSpeed = viewModel.currentSpeed.getValue() != null ? viewModel.currentSpeed.getValue() : 5;
        speedSlider.setValue(defaultSpeed);
        tvSpeed.setText("Viteză execuție: " + defaultSpeed);

        new MaterialAlertDialogBuilder(getContext())
                .setTitle("Rulează Manual")
                .setView(dialogView)
                .setNegativeButton("Anulare", null)
                .setPositiveButton("Start", (dialog, which) -> {
                    viewModel.ruleazaSecventaManuala((int) speedSlider.getValue(), (int) delaySlider.getValue(), cbLoop.isChecked());
                })
                .show();
    }

    @SuppressLint("MissingPermission")
    private AlertDialog showDeviceSelectionDialog(List<BluetoothDevice> devices) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Selectează un dispozitiv");
        List<String> deviceNames = new ArrayList<>();
        for (BluetoothDevice device : devices) deviceNames.add(device.getName() + "\n" + device.getAddress());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_list_item_1, deviceNames);
        builder.setAdapter(adapter, (dialog, which) -> viewModel.connectToDevice(devices.get(which)));
        builder.setNegativeButton("Anulare", (dialog, which) -> {
            dialog.dismiss();
            viewModel.stopScan();
        });
        builder.setOnCancelListener(dialog -> viewModel.stopScan());
        return builder.create();
    }

    private void updateUIState(boolean connected) {
        btnConnectDisconnect.setEnabled(true);
        setManualControlsEnabled(connected);

        if (connected) {
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
            btnConnectDisconnect.setText("Deconectare");
        } else {
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_red));
            btnConnectDisconnect.setText("Conectează");
            tvBaseAngle.setText("Bază: --°");
            tvArmAngle.setText("Braț: --°");
        }
    }

    private void setManualControlsEnabled(boolean enabled) {
        joystickArm.setEnabled(enabled);
        joystickBase.setEnabled(enabled);

        btnReset.setEnabled(enabled);
        btnMagnet.setEnabled(enabled);
        btnBanda.setEnabled(enabled);
        seekBarSpeed.setEnabled(enabled);
        btnAddStep.setEnabled(enabled);
        btnClearSequence.setEnabled(enabled);
        btnPlayPause.setEnabled(enabled);

        float alpha = enabled ? 1.0f : 0.5f;
        joystickArm.setAlpha(alpha);
        joystickBase.setAlpha(alpha);

        btnReset.setAlpha(alpha);
        btnAddStep.setAlpha(alpha);
        btnPlayPause.setAlpha(alpha);
        btnBanda.setAlpha(alpha);
        btnMagnet.setAlpha(alpha);
        btnClearSequence.setAlpha(alpha);
        btnSensor.setAlpha(alpha);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (scanDialog != null && scanDialog.isShowing()) {
            scanDialog.dismiss();
        }
    }

    private class StepsAdapter extends ArrayAdapter<String> {
        public StepsAdapter(Context context, List<String> steps) {
            super(context, 0, steps);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_step_list, parent, false);
            }
            String stepText = getItem(position);
            TextView tvText = convertView.findViewById(R.id.tvStepText);
            ImageButton btnDelete = convertView.findViewById(R.id.btnDeleteStep);

            tvText.setText(stepText);
            btnDelete.setOnClickListener(v -> viewModel.removeStep(position));

            return convertView;
        }
    }
}