/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewDebug.ExportedProperty;
import android.view.ViewDebug.FlagToString;
import android.view.ViewDebug.IntToString;

import com.google.common.base.Optional;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Exports {@link ExportedProperty} fields and methods the way the old AOSP ViewDebug did. */
public final class ViewDebugAttributeGenerator implements AttributeGenerator {
    private static final String TAG = ViewDebugAttributeGenerator.class.getSimpleName();

    private static final int CAPTURE_TIMEOUT = 4000; // ??? name assumed from AOSP ViewDebug

    private static HashMap<AccessibleObject, ExportedProperty> sAnnotations;
    private static HashMap<Class<?>, Field[]> sFieldsForClasses;
    private static HashMap<Class<?>, Method[]> sMethodsForClasses;

    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        dumpViewProperties(view.getContext(), view, xmlAttributeAdder);
    }

    private static Field[] getExportedPropertyFields(Class<?> klass) {
        if (sFieldsForClasses == null) {
            sFieldsForClasses = new HashMap<>();
        }
        if (sAnnotations == null) {
            sAnnotations = new HashMap<>(512);
        }

        final HashMap<Class<?>, Field[]> map = sFieldsForClasses;

        Field[] fields = map.get(klass);
        if (fields != null) {
            return fields;
        }

        final ArrayList<Field> foundFields = new ArrayList<>();
        try {
            fields = klass.getDeclaredFields();
        } catch (NoClassDefFoundError e) {
            Log.w(TAG, "Failed to export " + klass.getName());
            fields = new Field[0];
        }

        for (Field field : fields) {
            // Skip fields Robolectric instruments into shadowed classes.
            if (field.isAnnotationPresent(ExportedProperty.class)
                    && !field.getName().contains("$$robo$$")) {
                field.setAccessible(true);
                foundFields.add(field);
                sAnnotations.put(field, field.getAnnotation(ExportedProperty.class));
            }
        }

        fields = foundFields.toArray(new Field[foundFields.size()]);
        map.put(klass, fields);

        return fields;
    }

    private static Method[] getExportedPropertyMethods(Class<?> klass) {
        if (sMethodsForClasses == null) {
            sMethodsForClasses = new HashMap<>(100);
        }
        if (sAnnotations == null) {
            sAnnotations = new HashMap<>(512);
        }

        final HashMap<Class<?>, Method[]> map = sMethodsForClasses;

        Method[] methods = map.get(klass);
        if (methods != null) {
            return methods;
        }

        final ArrayList<Method> foundMethods = new ArrayList<>();
        try {
            methods = klass.getDeclaredMethods();
        } catch (NoClassDefFoundError e) {
            Log.w(TAG, "Failed to export " + klass.getName());
            methods = new Method[0];
        }

        for (Method method : methods) {
            if (method.getParameterTypes().length == 0
                    && method.isAnnotationPresent(ExportedProperty.class)
                    && method.getReturnType() != Void.class
                    && !method.getName().contains("$$robo$$")) {
                method.setAccessible(true);
                foundMethods.add(method);
                sAnnotations.put(method, method.getAnnotation(ExportedProperty.class));
            }
        }

        methods = foundMethods.toArray(new Method[foundMethods.size()]);
        map.put(klass, methods);

        return methods;
    }

    private static void dumpViewProperties(
            Context context, Object view, XmlAttributeAdder xmlAttributeAdder) {
        dumpViewProperties(context, view, xmlAttributeAdder, "");
    }

    static void dumpViewProperties(
            Context context, Object view, XmlAttributeAdder xmlAttributeAdder, String prefix) {
        if (view == null) {
            return;
        }

        final Set<String> writtenNames = new HashSet<>();
        Class<?> klass = view.getClass();
        do {
            exportFields(context, view, xmlAttributeAdder, klass, prefix, writtenNames);
            exportMethods(context, view, xmlAttributeAdder, klass, prefix, writtenNames);
            klass = klass.getSuperclass();
        } while (klass != Object.class);
    }

    private static Object callMethodOnAppropriateTheadBlocking(
            final Method method, final Object object)
            throws IllegalAccessException, InvocationTargetException, TimeoutException {
        if (!(object instanceof View)) {
            return method.invoke(object, (Object[]) null);
        }

        final View view = (View) object;
        Callable<Object> callable =
                new Callable<Object>() {
                    @Override
                    public Object call() throws IllegalAccessException, InvocationTargetException {
                        return method.invoke(view, (Object[]) null);
                    }
                };
        FutureTask<Object> future = new FutureTask<>(callable);
        // Try to use the handler provided by the view
        Handler handler = view.getHandler();
        // Fall back on using the main thread
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
        }
        // Posting and blocking on the handler's own thread would deadlock.
        if (handler.getLooper().getThread() == Thread.currentThread()) {
            return method.invoke(view, (Object[]) null);
        }
        handler.post(future);
        while (true) {
            try {
                return future.get(CAPTURE_TIMEOUT, TimeUnit.MILLISECONDS);
            } catch (ExecutionException e) {
                Throwable t = e.getCause();
                if (t instanceof IllegalAccessException) {
                    throw (IllegalAccessException) t;
                }
                if (t instanceof InvocationTargetException) {
                    throw (InvocationTargetException) t;
                }
                throw new RuntimeException("Unexpected exception", t);
            } catch (InterruptedException e) {
                // Call get again
            } catch (CancellationException e) {
                throw new RuntimeException("Unexpected cancellation exception", e);
            }
        }
    }

    private static void exportMethods(
            Context context,
            Object object,
            XmlAttributeAdder xmlAttributeAdder,
            Class<?> klass,
            String prefix,
            Set<String> writtenNames) {
        final Method[] methods = getExportedPropertyMethods(klass);
        for (Method method : methods) {
            try {
                Object methodValue = callMethodOnAppropriateTheadBlocking(method, object);
                final Class<?> returnType = method.getReturnType();
                final ExportedProperty property = sAnnotations.get(method);
                String categoryPrefix =
                        property.category().length() != 0 ? property.category() + ":" : "";

                if (returnType == int.class) {
                    if (property.resolveId() && context != null) {
                        final int id = (Integer) methodValue;
                        methodValue = resolveId(context, id);
                    } else {
                        final FlagToString[] flagsMapping = property.flagMapping();
                        if (flagsMapping.length > 0) {
                            final int intValue = (Integer) methodValue;
                            final String valuePrefix =
                                    categoryPrefix + prefix + method.getName() + '_';
                            exportUnrolledFlags(
                                    xmlAttributeAdder,
                                    flagsMapping,
                                    intValue,
                                    valuePrefix,
                                    writtenNames);
                        }

                        final IntToString[] mapping = property.mapping();
                        if (mapping.length > 0) {
                            final int intValue = (Integer) methodValue;
                            boolean mapped = false;
                            for (IntToString mapper : mapping) {
                                if (mapper.from() == intValue) {
                                    methodValue = mapper.to();
                                    mapped = true;
                                    break;
                                }
                            }

                            if (!mapped) {
                                methodValue = intValue;
                            }
                        }
                    }
                } else if (returnType == int[].class) {
                    final int[] array = (int[]) methodValue;
                    final String valuePrefix = categoryPrefix + prefix + method.getName() + '_';
                    final String suffix = "()";

                    exportUnrolledArray(
                            context,
                            xmlAttributeAdder,
                            property,
                            array,
                            valuePrefix,
                            suffix,
                            writtenNames);

                    continue;
                } else if (!returnType.isPrimitive()) {
                    if (property.deepExport()) {
                        dumpViewProperties(
                                context,
                                methodValue,
                                xmlAttributeAdder,
                                prefix + property.prefix());
                        continue;
                    }
                }

                writeEntry(
                        xmlAttributeAdder,
                        categoryPrefix + prefix + method.getName() + "()",
                        methodValue,
                        writtenNames);
            } catch (IllegalAccessException e) {
            } catch (InvocationTargetException e) {
            } catch (TimeoutException e) {
            }
        }
    }

    private static void exportFields(
            Context context,
            Object view,
            XmlAttributeAdder xmlAttributeAdder,
            Class<?> klass,
            String prefix,
            Set<String> writtenNames) {
        final Field[] fields = getExportedPropertyFields(klass);
        for (Field field : fields) {
            try {
                Object value = null;
                final Class<?> type = field.getType();
                final ExportedProperty property = sAnnotations.get(field);
                String categoryPrefix =
                        property.category().length() != 0 ? property.category() + ":" : "";

                if (type == int.class || type == byte.class) {
                    if (property.resolveId() && context != null) {
                        final int id = field.getInt(view);
                        value = resolveId(context, id);
                    } else {
                        final FlagToString[] flagsMapping = property.flagMapping();
                        if (flagsMapping.length > 0) {
                            final int intValue = field.getInt(view);
                            final String valuePrefix =
                                    categoryPrefix + prefix + field.getName() + '_';
                            exportUnrolledFlags(
                                    xmlAttributeAdder,
                                    flagsMapping,
                                    intValue,
                                    valuePrefix,
                                    writtenNames);
                        }

                        final IntToString[] mapping = property.mapping();
                        if (mapping.length > 0) {
                            final int intValue = field.getInt(view);
                            for (IntToString mapped : mapping) {
                                if (mapped.from() == intValue) {
                                    value = mapped.to();
                                    break;
                                }
                            }

                            if (value == null) {
                                value = intValue;
                            }
                        }
                    }
                } else if (type == int[].class) {
                    final int[] array = (int[]) field.get(view);
                    final String valuePrefix = categoryPrefix + prefix + field.getName() + '_';
                    final String suffix = "";

                    exportUnrolledArray(
                            context,
                            xmlAttributeAdder,
                            property,
                            array,
                            valuePrefix,
                            suffix,
                            writtenNames);

                    continue;
                } else if (!type.isPrimitive()) {
                    if (property.deepExport()) {
                        dumpViewProperties(
                                context,
                                field.get(view),
                                xmlAttributeAdder,
                                prefix + property.prefix());
                        continue;
                    }
                }

                if (value == null) {
                    value = field.get(view);
                }

                writeEntry(
                        xmlAttributeAdder,
                        categoryPrefix + prefix + field.getName(),
                        value,
                        writtenNames);
            } catch (IllegalAccessException e) {
            }
        }
    }

    private static void writeEntry(
            XmlAttributeAdder xmlAttributeAdder,
            String name,
            Object value,
            Set<String> writtenNames) {
        if (writtenNames.contains(name)) {
            return;
        }
        xmlAttributeAdder.addAttribute(name, stringForValue(value));
        writtenNames.add(name);
    }

    private static void exportUnrolledFlags(
            XmlAttributeAdder xmlAttributeAdder,
            FlagToString[] mapping,
            int intValue,
            String prefix,
            Set<String> writtenNames) {
        for (FlagToString flagMapping : mapping) {
            final boolean ifTrue = flagMapping.outputIf();
            final int maskResult = intValue & flagMapping.mask();
            final boolean test = maskResult == flagMapping.equals();
            if ((test && ifTrue) || (!test && !ifTrue)) {
                final String name = flagMapping.name();
                final String value = "0x" + Integer.toHexString(maskResult);
                writeEntry(xmlAttributeAdder, prefix + name, value, writtenNames);
            }
        }
    }

    private static void exportUnrolledArray(
            Context context,
            XmlAttributeAdder xmlAttributeAdder,
            ExportedProperty property,
            int[] array,
            String prefix,
            String suffix,
            Set<String> writtenNames) {
        final IntToString[] indexMapping = property.indexMapping();
        final boolean hasIndexMapping = indexMapping.length > 0;

        final IntToString[] mapping = property.mapping();
        final boolean hasMapping = mapping.length > 0;

        final boolean resolveId = property.resolveId() && context != null;
        final int valuesCount = array.length;

        for (int j = 0; j < valuesCount; j++) {
            String name;
            String value = null;

            final int intValue = array[j];

            name = String.valueOf(j);
            if (hasIndexMapping) {
                for (IntToString mapped : indexMapping) {
                    if (mapped.from() == j) {
                        name = mapped.to();
                        break;
                    }
                }
            }

            if (hasMapping) {
                for (IntToString mapped : mapping) {
                    if (mapped.from() == intValue) {
                        value = mapped.to();
                        break;
                    }
                }
            }

            if (resolveId) {
                if (value == null) {
                    value = resolveId(context, intValue);
                }
            } else {
                value = String.valueOf(intValue);
            }

            writeEntry(xmlAttributeAdder, prefix + name + suffix, value, writtenNames);
        }
    }

    static String resolveId(Context context, int id) {
        if (id >= 0) {
            return Optional.fromNullable(
                            ResourcesUtil.getResourceNameOrNull(context.getResources(), id))
                    .or("id/0x" + Integer.toHexString(id));
        }
        return "NO_ID";
    }

    private static String stringForValue(Object value) {
        if (value == null) {
            return "null";
        }
        String result = "[EXCEPTION]";
        try {
            result =
                    value.getClass().isArray()
                            ? Arrays.toString((Object[]) value)
                            : value.toString();
            return result.replace("\n", "\\n");
        } catch (Throwable t) {
            return result;
        }
    }
}
