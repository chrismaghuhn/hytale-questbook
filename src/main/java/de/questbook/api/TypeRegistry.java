package de.questbook.api;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maps the JSON "type" key to a Java class. Used for tasks and rewards,
 * so new types can be added without touching the loader.
 */
public final class TypeRegistry<T> {

    private final Class<T> base;
    private final Map<String, Class<? extends T>> types = new ConcurrentHashMap<>();

    public TypeRegistry(Class<T> base) {
        this.base = base;
    }

    public void register(String type, Class<? extends T> cls) {
        types.put(type.toLowerCase(Locale.ROOT), cls);
    }

    public Set<String> names() {
        return types.keySet();
    }

    /** New empty object of a registered type, or null. */
    public T create(String type) {
        Class<? extends T> cls = types.get(type.toLowerCase(Locale.ROOT));
        if (cls == null) {
            return null;
        }
        try {
            return cls.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** Gson factory: reads {"type": "...", ...} into the registered class. */
    public TypeAdapterFactory adapterFactory() {
        return new TypeAdapterFactory() {
            @Override
            @SuppressWarnings("unchecked")
            public <R> TypeAdapter<R> create(Gson gson, TypeToken<R> token) {
                if (token.getRawType() != base) {
                    return null;
                }
                TypeAdapterFactory self = this;
                return (TypeAdapter<R>) new TypeAdapter<T>() {
                    @Override
                    public void write(JsonWriter out, T value) throws IOException {
                        if (value == null) {
                            out.nullValue();
                            return;
                        }
                        TypeAdapter<T> delegate = (TypeAdapter<T>) gson.getDelegateAdapter(self, TypeToken.get(value.getClass()));
                        JsonObject obj = delegate.toJsonTree(value).getAsJsonObject();
                        JsonObject withType = new JsonObject();
                        withType.addProperty("type", typeOf(value));
                        for (var e : obj.entrySet()) {
                            withType.add(e.getKey(), e.getValue());
                        }
                        gson.toJson(withType, out);
                    }

                    @Override
                    public T read(JsonReader in) {
                        JsonElement tree = gson.fromJson(in, JsonElement.class);
                        if (tree == null || !tree.isJsonObject()) {
                            throw new JsonParseException("expected an object with a \"type\"");
                        }
                        JsonElement typeEl = tree.getAsJsonObject().get("type");
                        String type = typeEl == null ? "" : typeEl.getAsString().toLowerCase(Locale.ROOT);
                        Class<? extends T> cls = types.get(type);
                        if (cls == null) {
                            throw new JsonParseException("unknown " + base.getSimpleName() + " type \"" + type
                                    + "\" (known: " + String.join(", ", types.keySet()) + ")");
                        }
                        return gson.getDelegateAdapter(self, TypeToken.get(cls)).fromJsonTree(tree);
                    }
                };
            }
        };
    }

    private String typeOf(T value) {
        for (var e : types.entrySet()) {
            if (e.getValue() == value.getClass()) {
                return e.getKey();
            }
        }
        return value.getClass().getSimpleName();
    }
}
