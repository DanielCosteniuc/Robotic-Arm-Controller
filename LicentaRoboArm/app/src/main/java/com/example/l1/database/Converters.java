package com.example.l1.database;

import androidx.room.TypeConverter;


import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;

public class Converters {
    @TypeConverter
    public static String fromPasSecventaList(ArrayList<PasSecventa> list) {
        if (list == null) return null;
        Gson gson = new Gson();
        return gson.toJson(list);
    }

    @TypeConverter
    public static ArrayList<PasSecventa> toPasSecventaList(String value) {
        if (value == null) return null;
        Gson gson = new Gson();
        Type listType = new TypeToken<ArrayList<PasSecventa>>() {}.getType();
        return gson.fromJson(value, listType);
    }
}