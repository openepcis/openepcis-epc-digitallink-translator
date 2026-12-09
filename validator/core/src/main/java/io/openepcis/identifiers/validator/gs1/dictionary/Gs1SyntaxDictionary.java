/*
 * Copyright 2022-2026 benelog GmbH & Co. KG
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *     Unless required by applicable law or agreed to in writing, software
 *     distributed under the License is distributed on an "AS IS" BASIS,
 *     WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *     See the License for the specific language governing permissions and
 *     limitations under the License.
 */
package io.openepcis.identifiers.validator.gs1.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The GS1 Barcode Syntax Dictionary, read from the file GS1 publishes
 * ({@code gs1-syntax-dictionary.txt}, GS1 AISBL, Apache-2.0). It is the single source of
 * every AI format, check, pairing and Digital Link role the rule engine applies; to move to
 * a newer release, replace the file.
 */
public final class Gs1SyntaxDictionary {

    /** Class path location of the bundled dictionary. */
    public static final String RESOURCE = "/io/openepcis/identifiers/validator/gs1/gs1-syntax-dictionary.txt";

    private static final Pattern RELEASE = Pattern.compile("#\\s*Release:\\s*(\\S+)");
    private static final Pattern FLAGS = Pattern.compile("[*!?\"$%&'()+,\\-./:;<=>@\\[\\\\\\]^_`{|}~]+");
    private static final Pattern COMPONENT = Pattern.compile("\\[?([NXYZ])(\\.\\.)?(\\d+)]?((?:,[A-Za-z0-9]+)*)]?");
    private static final Pattern AI_RANGE = Pattern.compile("(\\d{2,4})(?:-(\\d{2,4}))?");

    private final String release;
    private final Map<String, AiSpec> byAi;
    private final Set<String> primaryKeys;
    private final Set<String> qualifiers;

    private Gs1SyntaxDictionary(final String release, final Map<String, AiSpec> byAi) {
        this.release = release;
        this.byAi = Collections.unmodifiableMap(byAi);
        final Set<String> keys = new TreeSet<>();
        final Set<String> quals = new TreeSet<>();
        for (final AiSpec spec : byAi.values()) {
            if (spec.isDigitalLinkPrimaryKey()) {
                keys.add(spec.ai());
                quals.addAll(spec.qualifiers());
            }
        }
        this.primaryKeys = Collections.unmodifiableSet(keys);
        this.qualifiers = Collections.unmodifiableSet(quals);
    }

    /** Loaded on first use, so code that never asks for the dictionary never reads the file. */
    private static final class Holder {
        private static final Gs1SyntaxDictionary INSTANCE = load();

        private static Gs1SyntaxDictionary load() {
            try (InputStream in = Gs1SyntaxDictionary.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new IllegalStateException("GS1 Barcode Syntax Dictionary not found on the class path: " + RESOURCE);
                }
                return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** The dictionary bundled with this library. */
    public static Gs1SyntaxDictionary bundled() {
        return Holder.INSTANCE;
    }

    /** Reads a dictionary in the format GS1 publishes. */
    public static Gs1SyntaxDictionary parse(final Reader reader) throws IOException {
        String release = "unknown";
        final Map<String, AiSpec> specs = new LinkedHashMap<>();
        final BufferedReader lines = new BufferedReader(reader);
        String line;
        int lineNumber = 0;
        while ((line = lines.readLine()) != null) {
            lineNumber++;
            if (line.startsWith("#")) {
                final Matcher m = RELEASE.matcher(line);
                if (m.find()) {
                    release = m.group(1);
                }
                continue;
            }
            if (line.isBlank()) {
                continue;
            }
            try {
                parseEntry(line, specs);
            } catch (RuntimeException e) {
                throw new IllegalStateException("GS1 Barcode Syntax Dictionary, line " + lineNumber + ": " + line, e);
            }
        }
        return new Gs1SyntaxDictionary(release, specs);
    }

    private static void parseEntry(final String line, final Map<String, AiSpec> specs) {
        final int hash = line.indexOf('#');
        final String title = hash < 0 ? "" : line.substring(hash + 1).trim();
        final String[] tokens = (hash < 0 ? line : line.substring(0, hash)).trim().split("\\s+");

        final Matcher range = AI_RANGE.matcher(tokens[0]);
        if (!range.matches()) {
            throw new IllegalArgumentException("not an AI or AI range: " + tokens[0]);
        }
        int next = 1;
        String flags = "";
        if (next < tokens.length && FLAGS.matcher(tokens[next]).matches()) {
            flags = tokens[next++];
        }

        final List<AiComponent> components = new ArrayList<>();
        final List<List<List<String>>> required = new ArrayList<>();
        final List<String> excluded = new ArrayList<>();
        List<List<String>> qualifierSequences = null;

        for (; next < tokens.length; next++) {
            final String token = tokens[next];
            final Matcher component = COMPONENT.matcher(token);
            if (component.matches()) {
                final int length = Integer.parseInt(component.group(3));
                final boolean variable = component.group(2) != null;
                final String linters = component.group(4);
                components.add(new AiComponent(
                        component.group(1).charAt(0),
                        variable ? 1 : length,
                        length,
                        token.startsWith("["),
                        linters.isEmpty() ? List.of() : List.of(linters.substring(1).split(","))));
            } else if (token.startsWith("req=")) {
                final List<List<String>> alternatives = new ArrayList<>();
                for (final String alternative : token.substring(4).split(",")) {
                    alternatives.add(List.of(alternative.split("\\+")));
                }
                required.add(List.copyOf(alternatives));
            } else if (token.startsWith("ex=")) {
                excluded.addAll(List.of(token.substring(3).split(",")));
            } else if (token.equals("dlpkey")) {
                qualifierSequences = List.of();
            } else if (token.startsWith("dlpkey=")) {
                final List<List<String>> sequences = new ArrayList<>();
                for (final String sequence : token.substring(7).split("\\|")) {
                    sequences.add(List.of(sequence.split(",")));
                }
                qualifierSequences = List.copyOf(sequences);
            } else {
                throw new IllegalArgumentException("unknown token: " + token);
            }
        }

        final int first = Integer.parseInt(range.group(1));
        final int last = range.group(2) == null ? first : Integer.parseInt(range.group(2));
        final int width = range.group(1).length();
        for (int ai = first; ai <= last; ai++) {
            final String code = String.format("%0" + width + "d", ai);
            specs.put(code, new AiSpec(code, title, flags.contains("*"), flags.contains("?"),
                    List.copyOf(components), List.copyOf(required), List.copyOf(excluded), qualifierSequences));
        }
    }

    /** The release date GS1 stamps on the file, e.g. {@code 2026-01-27}. */
    public String release() {
        return release;
    }

    public Optional<AiSpec> find(final String ai) {
        return Optional.ofNullable(byAi.get(ai));
    }

    public boolean contains(final String ai) {
        return byAi.containsKey(ai);
    }

    public Collection<AiSpec> all() {
        return byAi.values();
    }

    /** The AIs that are primary keys of a GS1 Digital Link URI ({@code dlpkey} in the dictionary), sorted. */
    public Set<String> digitalLinkPrimaryKeys() {
        return primaryKeys;
    }

    /** The AIs that are a key qualifier of at least one Digital Link primary key. */
    public Set<String> digitalLinkQualifiers() {
        return qualifiers;
    }

    /**
     * Whether {@code ai} matches a dictionary AI pattern, in which {@code n} stands for any
     * digit ({@code 310n} matches 3100 to 3109).
     */
    public static boolean matches(final String pattern, final String ai) {
        if (pattern.length() != ai.length()) {
            return false;
        }
        for (int i = 0; i < pattern.length(); i++) {
            final char p = pattern.charAt(i);
            if (p != 'n' && p != ai.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
