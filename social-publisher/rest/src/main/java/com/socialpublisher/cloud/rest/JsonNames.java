package com.socialpublisher.cloud.rest;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Turns the Java path of a bad field ("items[0].imageUrl") into the name in the caller's JSON ("items[0].image_url"). */
final class JsonNames {
    private JsonNames() {
    }

    static String of(Class<?> type, String path) {
        if (type == null) {
            return path;
        }
        List<String> out = new ArrayList<>();
        Class<?> current = type;
        for (String segment : path.split("\\.")) {
            String index = "";
            String name = segment;
            int bracket = segment.indexOf('[');
            if (bracket >= 0) {
                name = segment.substring(0, bracket);
                index = segment.substring(bracket);
            }
            Field field = current == null ? null : field(current, name);
            String json = name;
            Class<?> next = null;
            if (field != null) {
                JsonProperty property = field.getAnnotation(JsonProperty.class);
                if (property == null) {
                    property = getterAnnotation(current, name);
                }
                if (property != null && !property.value().isEmpty()) {
                    json = property.value();
                }
                next = elementType(field);
            }
            out.add(json + index);
            current = next;
        }
        return String.join(".", out);
    }

    private static JsonProperty getterAnnotation(Class<?> type, String name) {
        String suffix = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (String prefix : new String[] {"get", "is"}) {
            try {
                return type.getMethod(prefix + suffix).getAnnotation(JsonProperty.class);
            } catch (NoSuchMethodException e) {
                // try the next form
            }
        }
        return null;
    }

    private static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                // keep looking in the parent
            }
        }
        return null;
    }

    private static Class<?> elementType(Field field) {
        Type generic = field.getGenericType();
        if (generic instanceof ParameterizedType p && Collection.class.isAssignableFrom(field.getType())
                && p.getActualTypeArguments().length == 1 && p.getActualTypeArguments()[0] instanceof Class<?> c) {
            return c;
        }
        return field.getType();
    }
}
