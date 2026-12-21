import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MixinScan {
    record Hook(String owner, String target, String method, String kind, String at, int priority, String where) {
    }

    private static final Map<String, String> NAMES = new TreeMap<>();

    public static void main(String[] args) throws IOException {
        if (args.length > 2) {
            mappings(Path.of(args[2]));
        }
        List<Hook> ours = new ArrayList<>();
        jar(Files.readAllBytes(Path.of(args[0])), "shatter_gui", ours);
        List<Hook> others = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of(args[1]))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".jar")).sorted().toList()) {
                jar(Files.readAllBytes(file), file.getFileName().toString(), others);
            }
        }
        Map<String, TreeSet<String>> same = new TreeMap<>();
        Map<String, TreeSet<String>> near = new TreeMap<>();
        for (Hook our : ours) {
            for (Hook other : others) {
                if (!our.target.equals(other.target)) {
                    continue;
                }
                if (our.method.equals(other.method) && !our.kind.equals("Accessor")) {
                    same.computeIfAbsent(name(our.target) + "." + name(our.method), k -> new TreeSet<>())
                            .add("ours " + our.kind + " at " + names(our.at) + " | " + other.owner + " " + other.kind + " at "
                                    + names(other.at) + " prio " + other.priority + " (" + other.where + ")");
                } else {
                    near.computeIfAbsent(name(our.target), k -> new TreeSet<>()).add(other.owner + ": " + other.kind + " " + name(other.method));
                }
            }
        }
        System.out.println("ours: " + ours.size() + " hooks, others: " + others.size() + " hooks");
        same.forEach((k, v) -> {
            System.out.println("SAME METHOD " + k);
            v.forEach(line -> System.out.println("    " + line));
        });
        near.forEach((k, v) -> System.out.println("SAME CLASS " + k + " <- " + v.size() + " other hooks from "
                + new TreeSet<>(v.stream().map(s -> s.substring(0, s.indexOf(": "))).toList())));
    }

    private static void mappings(Path tiny) throws IOException {
        for (String line : Files.readAllLines(tiny)) {
            String[] p = line.strip().split("\t");
            if (p[0].equals("c") && p.length >= 3) {
                NAMES.put(p[p.length - 2].replace('/', '.'), p[p.length - 1].replace('/', '.'));
            } else if ((p[0].equals("m") || p[0].equals("f")) && p.length >= 4) {
                NAMES.put(p[p.length - 2], p[p.length - 1]);
            }
        }
    }

    private static String name(String raw) {
        return NAMES.getOrDefault(raw, raw);
    }

    private static String names(String text) {
        Matcher m = Pattern.compile("(net/minecraft/)?(class|method|field)_\\d+(\\$class_\\d+)?").matcher(text);
        return m.replaceAll(r -> Matcher.quoteReplacement(name(r.group().replace('/', '.')).replaceAll(".*\\.", "")));
    }

    private static void jar(byte[] bytes, String owner, List<Hook> out) throws IOException {
        Map<String, String> refs = new TreeMap<>();
        Map<String, byte[]> classes = new TreeMap<>();
        List<Map.Entry<String, byte[]>> nested = new ArrayList<>();
        TreeSet<String> packages = new TreeSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                zip.transferTo(data);
                String name = entry.getName();
                if (name.endsWith(".class")) {
                    classes.put(name, data.toByteArray());
                } else if (name.endsWith(".jar")) {
                    nested.add(Map.entry(owner + "!" + name.substring(name.lastIndexOf('/') + 1), data.toByteArray()));
                } else if (name.endsWith(".json") && !name.contains("/")) {
                    String text = data.toString(StandardCharsets.UTF_8);
                    Matcher pack = Pattern.compile("\"package\"\\s*:\\s*\"([^\"]+)\"").matcher(text);
                    if (pack.find()) {
                        packages.add(pack.group(1).replace('.', '/') + "/");
                    }
                    if (text.contains("\"mappings\"")) {
                        refmap(text, refs);
                    }
                }
            }
        }
        for (Map.Entry<String, byte[]> c : classes.entrySet()) {
            if (packages.stream().anyMatch(c.getKey()::startsWith)) {
                mixin(c.getValue(), owner, refs, out);
            }
        }
        for (Map.Entry<String, byte[]> inner : nested) {
            jar(inner.getValue(), inner.getKey(), out);
        }
    }

    private static void refmap(String text, Map<String, String> refs) {
        int data = text.indexOf("\"data\"");
        String body = data > 0 ? text.substring(0, data) : text;
        Matcher section = Pattern.compile("\"([\\w/$]+)\"\\s*:\\s*\\{([^{}]*)\\}").matcher(body);
        while (section.find()) {
            Matcher pair = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(section.group(2));
            while (pair.find()) {
                refs.put(section.group(1) + "#" + pair.group(1), pair.group(2));
            }
        }
    }

    private static Object value(AnnotationNode a, String key) {
        if (a == null || a.values == null) {
            return null;
        }
        for (int i = 0; i < a.values.size(); i += 2) {
            if (a.values.get(i).equals(key)) {
                return a.values.get(i + 1);
            }
        }
        return null;
    }

    private static List<?> list(Object value) {
        return value == null ? List.of() : value instanceof List<?> l ? l : List.of(value);
    }

    private static String simple(String desc) {
        return desc.substring(desc.lastIndexOf('/') + 1, desc.length() - 1);
    }

    private static String methodName(String ref) {
        String s = ref;
        int paren = s.indexOf('(');
        if (paren >= 0) {
            s = s.substring(0, paren);
        }
        int owner = s.lastIndexOf(';');
        s = owner >= 0 ? s.substring(owner + 1) : s;
        int dot = s.lastIndexOf('.');
        return (dot >= 0 ? s.substring(dot + 1) : s).replace("*", "");
    }

    private static void mixin(byte[] bytes, String owner, Map<String, String> refs, List<Hook> out) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
        List<AnnotationNode> all = new ArrayList<>();
        if (node.invisibleAnnotations != null) {
            all.addAll(node.invisibleAnnotations);
        }
        if (node.visibleAnnotations != null) {
            all.addAll(node.visibleAnnotations);
        }
        AnnotationNode mixin = all.stream().filter(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")).findFirst().orElse(null);
        if (mixin == null) {
            return;
        }
        List<String> targets = new ArrayList<>();
        list(value(mixin, "value")).forEach(t -> targets.add(((Type) t).getClassName()));
        list(value(mixin, "targets")).forEach(t -> targets.add(refs.getOrDefault(node.name + "#" + t, (String) t).replace('/', '.')));
        int priority = value(mixin, "priority") instanceof Integer p ? p : 1000;
        String where = node.name.substring(node.name.lastIndexOf('/') + 1);
        for (MethodNode method : node.methods) {
            List<AnnotationNode> notes = new ArrayList<>();
            if (method.visibleAnnotations != null) {
                notes.addAll(method.visibleAnnotations);
            }
            if (method.invisibleAnnotations != null) {
                notes.addAll(method.invisibleAnnotations);
            }
            for (AnnotationNode note : notes) {
                String kind = simple(note.desc);
                if (kind.equals("Overwrite")) {
                    targets.forEach(t -> out.add(new Hook(owner, t, method.name, kind, "-", priority, where)));
                    continue;
                }
                boolean accessor = kind.equals("Accessor") || kind.equals("Invoker");
                List<?> methods = list(value(note, "method"));
                if (methods.isEmpty() && !accessor) {
                    continue;
                }
                List<String> at = new ArrayList<>();
                for (Object a : list(value(note, "at"))) {
                    AnnotationNode point = (AnnotationNode) a;
                    Object target = value(point, "target");
                    String t = target == null ? "" : refs.getOrDefault(node.name + "#" + target, (String) target);
                    at.add(value(point, "value") + (t.isEmpty() ? "" : " " + t.replaceAll("\\(.*", "")));
                }
                for (Object m : accessor ? List.of(String.valueOf(value(note, "value"))) : methods) {
                    String ref = refs.getOrDefault(node.name + "#" + m, (String) m);
                    targets.forEach(t -> out.add(new Hook(owner, t, methodName(ref), accessor ? "Accessor" : kind,
                            String.join(", ", at), priority, where)));
                }
            }
        }
    }
}
