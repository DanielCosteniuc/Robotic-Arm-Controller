package com.example.l1.database;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

@Database(entities = {EvenimentMiscare.class, SecventaSalvata.class}, version = 1, exportSchema = false)
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {

    public abstract AppDao appDao();

    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, "robotic_arm_database")

                            // --- MODIFICAREA VITALĂ ESTE AICI ---
                            // Adaugă această linie:
                            .fallbackToDestructiveMigration()
                            // --- SFÂRȘIT MODIFICARE ---

                            .build();
                }
            }
        }
        return INSTANCE;
    }
}