package ink.astrius.create_avionics.compat;

import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls into other mods by name, so they aren't build dependencies (Create Simurail, Create:
 * Loconautics, the weather mods). Methods are matched by name and argument types, and every lookup
 * is cached; a missing class, method or field, or one that throws,
 * reads as null.
 */
public final class Reflect {

    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();
    private static final Map<String, Optional<Field>> FIELDS = new ConcurrentHashMap<>();

    private Reflect() {
    }

    /** Call a public method (its own, inherited, or an interface default) with these arguments. */
    public static @Nullable Object call(final Object target, final String name, final Object... args) {
        final Method method = METHODS.computeIfAbsent(target.getClass().getName() + "#" + name + signature(args),
                k -> find(target.getClass(), name, args)).orElse(null);
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(target, args);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Call a method of any visibility (declared on the class or a superclass) with these
     * arguments, matched by name and arity; for protected hooks another mod exposes to subclasses.
     */
    public static @Nullable Object callDeclared(final Object target, final String name, final Object... args) {
        final Method method = METHODS.computeIfAbsent(target.getClass().getName() + "#declared:" + name + "/" + args.length, k -> {
            for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                for (final Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                        try {
                            m.setAccessible(true);
                            return Optional.of(m);
                        } catch (final RuntimeException e) {
                            return Optional.empty();
                        }
                    }
                }
            }
            return Optional.empty();
        }).orElse(null);
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(target, args);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Read a field, public or not, declared on the class or a superclass. */
    public static @Nullable Object field(final Object target, final String name) {
        final Field field = FIELDS.computeIfAbsent(target.getClass().getName() + "." + name, k -> {
            for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    final Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return Optional.of(f);
                } catch (final ReflectiveOperationException | RuntimeException e) {
                    // look further up
                }
            }
            return Optional.empty();
        }).orElse(null);
        if (field == null) {
            return null;
        }
        try {
            return field.get(target);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Call a public static method of the named class with these arguments. */
    public static @Nullable Object callStatic(final String owner, final String name, final Object... args) {
        final Method method = METHODS.computeIfAbsent(owner + "#" + name + signature(args), k -> {
            final Class<?> type = type(owner);
            return type == null ? Optional.empty() : find(type, name, args);
        }).orElse(null);
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(null, args);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Read a public static field of the named class. */
    public static @Nullable Object staticField(final String owner, final String name) {
        final Field field = FIELDS.computeIfAbsent(owner + "." + name, k -> {
            final Class<?> type = type(owner);
            try {
                return type == null ? Optional.empty() : Optional.of(type.getField(name));
            } catch (final ReflectiveOperationException | RuntimeException e) {
                return Optional.empty();
            }
        }).orElse(null);
        if (field == null) {
            return null;
        }
        try {
            return field.get(null);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Construct the named class with a public constructor that takes these arguments, or null.
     * Constructors are matched by arity and argument type, and cached per class and arity.
     */
    public static @Nullable Object construct(final String owner, final Object... args) {
        final Class<?> type = type(owner);
        if (type == null) {
            return null;
        }
        for (final java.lang.reflect.Constructor<?> c : type.getConstructors()) {
            final Class<?>[] params = c.getParameterTypes();
            if (params.length != args.length) {
                continue;
            }
            boolean fits = true;
            for (int i = 0; i < params.length && fits; i++) {
                fits = args[i] == null ? !params[i].isPrimitive() : params[i].isInstance(args[i]);
            }
            if (!fits) {
                continue;
            }
            try {
                return c.newInstance(args);
            } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
                return null;
            }
        }
        return null;
    }

    /** Whether the object is an instance of the named class or interface; false if it can't be loaded. */
    public static boolean isInstance(final String owner, final @Nullable Object object) {
        final Class<?> type = type(owner);
        return type != null && type.isInstance(object);
    }

    /**
     * A class a module reaches by name, the members it uses on it (methods or fields, any
     * visibility, on the class or a superclass), and what depends on them, for the log.
     */
    public record Need(String className, List<String> members, String forWhat) {
        public static Need of(final String forWhat, final String className, final String... members) {
            return new Need(className, List.of(members), forWhat);
        }
    }

    /** What of a need is missing: the class, or the members it lacks; empty if all is there. */
    public static List<String> missing(final Need need) {
        final Class<?> type = type(need.className());
        if (type == null) {
            return List.of(need.className());
        }
        final List<String> out = new java.util.ArrayList<>();
        for (final String member : need.members()) {
            if (!hasMember(type, member)) {
                out.add(type.getSimpleName() + "." + member);
            }
        }
        return out;
    }

    private static boolean hasMember(final Class<?> type, final String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (final Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name)) {
                    return true;
                }
            }
            for (final Field f : c.getDeclaredFields()) {
                if (f.getName().equals(name)) {
                    return true;
                }
            }
        }
        for (final Method m : type.getMethods()) {
            if (m.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable Class<?> type(final String name) {
        try {
            return Class.forName(name, false, Reflect.class.getClassLoader());
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    /** The public method of that name whose parameters take these arguments (overloads told apart by type). */
    private static Optional<Method> find(final Class<?> type, final String name, final Object[] args) {
        for (final Method m : type.getMethods()) {
            if (m.getName().equals(name) && accepts(m.getParameterTypes(), args)) {
                m.setAccessible(true);
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    private static boolean accepts(final Class<?>[] params, final Object[] args) {
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            if (args[i] == null ? params[i].isPrimitive() : !box(params[i]).isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(final Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        return switch (type.getName()) {
            case "int" -> Integer.class;
            case "long" -> Long.class;
            case "float" -> Float.class;
            case "double" -> Double.class;
            case "boolean" -> Boolean.class;
            case "byte" -> Byte.class;
            case "short" -> Short.class;
            case "char" -> Character.class;
            default -> Void.class;
        };
    }

    /** Cache key part for a call: the arguments' classes, so overloads of one arity are kept apart. */
    private static String signature(final Object[] args) {
        final StringBuilder out = new StringBuilder("(");
        for (final Object arg : args) {
            out.append(arg == null ? "null" : arg.getClass().getName()).append(',');
        }
        return out.append(')').toString();
    }
}
