package com.example.l1.database;

public class PasSecventa {
    public int baza;
    public int brat;
    public int viteza;
    public boolean magnetOn;
    public long delayDupaPas;

    // Constructor gol necesar pentru Gson/Room
    public PasSecventa() {}

    public PasSecventa(int baza, int brat, int viteza, boolean magnetOn, long delayDupaPas) {
        this.baza = baza;
        this.brat = brat;
        this.viteza = viteza;
        this.magnetOn = magnetOn;
        this.delayDupaPas = delayDupaPas;
    }

    public String getComandaGOTO() {
        // Trimitem și viteza în comanda GOTO
        return String.format("GOTO:%d,%d,%d", baza, brat, viteza);
    }

    public String getComandaMagnet() {
        return magnetOn ? "MAGNET:1" : "MAGNET:0";
    }
}