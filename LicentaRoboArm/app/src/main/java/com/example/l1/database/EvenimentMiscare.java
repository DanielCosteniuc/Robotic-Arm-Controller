package com.example.l1.database;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "jurnal_miscari")
public class EvenimentMiscare {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public long timestamp; // Data și ora

    // Am redenumit 'tipComanda' în 'tipEveniment'
    public String tipEveniment; // Ex: "SECVENTA_START", "ARM_UP", "MAGNET:1"

    // NOU: Coloană pentru a stoca numele secvenței asociate
    public String numeSecventaAsociata; // null dacă e mișcare manuală

    // Constructor gol
    public EvenimentMiscare() {}

    // Constructor modificat
    public EvenimentMiscare(long timestamp, String tipEveniment, String numeSecventaAsociata) {
        this.timestamp = timestamp;
        this.tipEveniment = tipEveniment;
        this.numeSecventaAsociata = numeSecventaAsociata;
    }
}