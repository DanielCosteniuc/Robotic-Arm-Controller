package com.example.l1.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface AppDao {

    // --- SECVENȚE ---
    @Insert
    void salveazaSecventa(SecventaSalvata secventa);

    @Delete
    void stergeSecventa(SecventaSalvata secventa);

    @Query("SELECT * FROM secvente_salvate ORDER BY id DESC")
    LiveData<List<SecventaSalvata>> getToateSecventele();

    @Query("SELECT * FROM secvente_salvate WHERE numeSecventa = :nume LIMIT 1")
    SecventaSalvata getSecventaDupaNume(String nume);

    // --- JURNAL ---
    @Insert
    void adaugaEveniment(EvenimentMiscare eveniment);

    @Query("UPDATE jurnal_miscari SET numeSecventaAsociata = :numeNou WHERE numeSecventaAsociata = :numeVechi")
    void redenumesteEvenimenteLog(String numeVechi, String numeNou);

    @Update
    void update(SecventaSalvata secventa);

    // --- STATISTICI ---

    /**
     * 1. METODA PENTRU UI (LIVE DATA) - SE ACTUALIZEAZĂ SINGURĂ
     * Aceasta returnează LiveData, deci pagina va ști când se schimbă ceva.
     */
    // Modificăm query-ul pentru a lua și descrierea din tabelul de secvențe salvate
    @Query("SELECT j.numeSecventaAsociata as nume, s.descriere as descriere, COUNT(j.id) as count " +
            "FROM jurnal_miscari j " +
            "LEFT JOIN secvente_salvate s ON j.numeSecventaAsociata = s.numeSecventa " +
            "WHERE j.timestamp BETWEEN :start AND :end " +
            "AND j.tipEveniment = 'SECVENTA_COMPLETED' " +
            "AND j.numeSecventaAsociata IS NOT NULL " +
            "GROUP BY j.numeSecventaAsociata " +
            "ORDER BY count DESC")
    LiveData<List<StatsBySequence>> getStatisticiSecventeLive(long start, long end);


    /**
     * 2. METODA PENTRU EXPORT CSV (LISTĂ SIMPLĂ)
     * Aceasta o folosim doar la butonul de export, pe fundal.
     */
    @Query("SELECT j.numeSecventaAsociata as nume, s.descriere as descriere, COUNT(j.id) as count " +
            "FROM jurnal_miscari j " +
            "LEFT JOIN secvente_salvate s ON j.numeSecventaAsociata = s.numeSecventa " +
            "WHERE j.timestamp BETWEEN :start AND :end " +
            "AND j.tipEveniment = 'SECVENTA_COMPLETED' " +
            "AND j.numeSecventaAsociata IS NOT NULL " +
            "GROUP BY j.numeSecventaAsociata " +
            "ORDER BY count DESC")
    List<StatsBySequence> getStatisticiSecvente(long start, long end);
}