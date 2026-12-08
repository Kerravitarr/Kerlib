///
/// The MIT License
///
/// Copyright 2026 Ilia Pushkin (github.com/Kerravitarr).
///
/// Permission is hereby granted, free of charge, to any person obtaining a copy
/// of this software and associated documentation files (the "Software"), to deal
/// in the Software without restriction, including without limitation the rights
/// to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
/// copies of the Software, and to permit persons to whom the Software is
/// furnished to do so, subject to the following conditions:
///
/// The above copyright notice and this permission notice shall be included in
/// all copies or substantial portions of the Software.
///
/// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
/// IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
/// FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
/// AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
/// LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
/// OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
/// THE SOFTWARE.
/// 
/// 
/// Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
///

package kerlib;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

///Класс, который ищет различия в строках алгоритмом Майерса (O((N+M)*D))
///
/// @author Ilia Pushkin (github.com/Kerravitarr)
public class StringDiff {
    ///Разбиение всего текста на блоки
    public enum Tag { SAME, DEL, ADD }
    ///Один блок текста
    public record Step(Tag tag, String text) {}
    ///Посимвольный diff: удалённое помечается [-...-], добавленное {+...+}
    /// @param oldMarked что было
    /// @param newMarked что стало
    /// @param added сколько добавили
    /// @param removed сколько удалили
    public record Inline(String oldMarked, String newMarked, int added, int removed) {
        @Override
        public String toString() {
            return String.format("+%d −%d | было: «%s» | стало: «%s»",
                    added, removed, oldMarked, newMarked);
        }
    }
    private StringDiff() {}
    ///Прямое сравнение двух строк
    ///@param a базовая строка
    ///@param b новая (изменённая) строка
    ///@return результат сравнения двух строк
    public static Inline inline(String a, String b) {
        var steps = diff(splitChars(a), splitChars(b));
        var oldM = new StringBuilder();
        var newM = new StringBuilder();
        var del = new StringBuilder();
        var add = new StringBuilder();
        int added = 0, removed = 0;
        for (var s : steps) {
            switch (s.tag()) {
                case DEL -> { del.append(s.text()); removed += s.text().length(); }
                case ADD -> { add.append(s.text()); added += s.text().length(); }
                case SAME -> {
                    flush(del, add, oldM, newM);
                    oldM.append(s.text());
                    newM.append(s.text());
                }
            }
        }
        flush(del, add, oldM, newM);
        return new Inline(oldM.toString(), newM.toString(), added, removed);
    }

    ///Построчный diff в unified-формате.
    ///@param a базовый текст
    ///@param b новый (изменённый) текст
    ///@return результат сравнения двух текстов. На этот раз тут будет строка только с теми изменениями, которые по факту есть
    public static String unified(String a, String b) {
        var steps = diff(splitLines(a), splitLines(b));
        var sb = new StringBuilder();
        for (var s : steps)
            switch (s.tag()) {
                case SAME -> sb.append("  ").append(s.text()).append('\n');
                case DEL  -> sb.append("- ").append(s.text()).append('\n');
                case ADD  -> sb.append("+ ").append(s.text()).append('\n');
            }
        return sb.toString();
    }

    /// Обобщённый Майерс: минимальный edit script двух последовательностей.
    ///@param a базовый массив
    ///@param b новый (изменённый) массив
    ///@return все разницы между последовательностями
    public static <T> List<Step> diff(List<T> a, List<T> b) {
        int n = a.size(), m = b.size();
        if (n == 0 && m == 0) return List.of();
        if (n == 0)
            return b.stream().map(t -> new Step(Tag.ADD, String.valueOf(t))).toList();
        if (m == 0)
            return a.stream().map(t -> new Step(Tag.DEL, String.valueOf(t))).toList();

        int max = n + m;
        var trace = new ArrayList<int[]>();
        var v = new int[2 * max + 2]; // нули подходят: каноническое v[1] = 0
        int found = -1;
        outer:
        for (int d = 0; d <= max; d++) {
            trace.add(v.clone());
            for (int k = -d; k <= d; k += 2) {
                int idx = k + max;
                int x = (k == -d || (k != d && v[idx - 1] < v[idx + 1]))
                        ? v[idx + 1]        // шаг вниз (вставка)
                        : v[idx - 1] + 1;   // шаг вправо (удаление)
                int y = x - k;
                while (x < n && y < m && a.get(x).equals(b.get(y))) { x++; y++; }
                v[idx] = x;
                if (x >= n && y >= m) { found = d; break outer; }
            }
        }
        var steps = new ArrayList<Step>();
        int x = n, y = m;
        for (int d = found; d > 0; d--) {
            var setv = trace.get(d); // trace[d] — состояние v ПЕРЕД раундом d (концы раунда d−1)
            int k = x - y;
            int idx = k + max;
            int prevK = (k == -d || (k != d && setv[idx - 1] < setv[idx + 1])) ? k + 1 : k - 1;
            int prevX = setv[prevK + max];
            int prevY = prevX - prevK;
            while (x > prevX && y > prevY) { x--; y--; steps.add(new Step(Tag.SAME, String.valueOf(a.get(x)))); }
            if (x == prevX) { y--; steps.add(new Step(Tag.ADD, String.valueOf(b.get(y)))); }
            else            { x--; steps.add(new Step(Tag.DEL, String.valueOf(a.get(x)))); }
            x = prevX;
            y = prevY;
        }
        while (x > 0 && y > 0) { x--; y--; steps.add(new Step(Tag.SAME, String.valueOf(a.get(x)))); }
        Collections.reverse(steps);
        return steps;
    }
    ///Сохранить изменения в виде красивого форматированного текста
    private static void flush(StringBuilder del, StringBuilder add,
                              StringBuilder oldM, StringBuilder newM) {
        if (del.length() > 0) { oldM.append("[-").append(del).append("-]"); del.setLength(0); }
        if (add.length() > 0) { newM.append("{+").append(add).append("+}"); add.setLength(0); }
    }
    ///Разбивает текст на массив символов
    private static List<String> splitChars(String s) {
        var r = new ArrayList<String>(s.length());
        s.codePoints().forEach(cp -> r.add(new String(Character.toChars(cp))));
        return r;
    }
    ///Разбивает текст на массив строк
    private static List<String> splitLines(String s) {
        return Arrays.asList(s.split("\n", -1));
    }
}
