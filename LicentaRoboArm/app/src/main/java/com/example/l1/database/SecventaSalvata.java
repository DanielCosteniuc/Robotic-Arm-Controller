package com.example.l1.database;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import androidx.room.TypeConverters;
import java.util.ArrayList;

@Entity(tableName = "secvente_salvate")
@TypeConverters({Converters.class})
public class SecventaSalvata {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public String numeSecventa;
    public String descriere; // <--- CÂMP NOU

    public ArrayList<PasSecventa> pasi;

    public SecventaSalvata() {}

    // Constructor actualizat
    public SecventaSalvata(String numeSecventa, String descriere, ArrayList<PasSecventa> pasi) {
        this.numeSecventa = numeSecventa;
        this.descriere = descriere;
        this.pasi = pasi;
    }
}