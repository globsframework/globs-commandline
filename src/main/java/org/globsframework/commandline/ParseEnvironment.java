package org.globsframework.commandline;

import org.globsframework.core.metamodel.GlobType;
import org.globsframework.core.metamodel.fields.Field;
import org.globsframework.core.model.Glob;
import org.globsframework.core.model.MutableGlob;
import org.globsframework.core.utils.StringConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;

public class ParseEnvironment {

    private static final Logger LOGGER = LoggerFactory.getLogger(ParseEnvironment.class);


    public static Glob parseEnv(String prefix, GlobType type) throws EnvironmentVariableNotSetException {
        return parse(prefix, type, System.getenv());
    }

    public static Glob parseEnv(String prefix, Glob options) throws EnvironmentVariableNotSetException {
        return parse(prefix, options.duplicate(), System.getenv());
    }

    /**
     * Same as {@link #parseEnv(String, GlobType)} but reads the given map instead of {@code System.getenv()}.
     */
    public static Glob parse(String prefix, GlobType type, Map<String, String> envVars) throws EnvironmentVariableNotSetException {
        MutableGlob instantiate = type.instantiate();
        return parse(prefix, instantiate, envVars);
    }

    private static MutableGlob parse(String prefix, MutableGlob option, Map<String, String> envVars) throws EnvironmentVariableNotSetException {
        GlobType type = option.getType();
        Field[] fields = type.getFields();
        for (Field field : fields) {
            String envVar = convertToEnvVar(prefix, field);
            String val = envVars.get(envVar);
            if (val != null) {
                StringConverter.FromStringConverter converter = StringConverter.createConverter(field,
                        field.findOptAnnotation(ArraySeparator.KEY).map(glob -> glob.get(ArraySeparator.SEPARATOR)).orElse(","));
                converter.convert(option, val);
                LOGGER.info("Environment value " + val + " from envvar : " + envVar + " applied to " + field.getFullName());
            }
            if (fieldsHasNoValueAndHasADefaultValue(option, field)) {
                option.setValue(field, field.getDefaultValue());
                LOGGER.info("EnvVar not found (" + envVar + ") but Default value " + field.getDefaultValue() + " applied to " + field.getFullName());
            } else if (fieldsHasNoValue(option, field)) {
                LOGGER.info("EnvVar not set (" + envVar + ")");
            }
        }

        checkThatMandatoryFieldsAreFilled(type, option, prefix);

        return option;
    }

    private static boolean fieldsHasNoValue(MutableGlob instantiate, Field field) {
        return !instantiate.isSet(field);
    }

    private static boolean fieldsHasNoValueAndHasADefaultValue(MutableGlob instantiate, Field field) {
        return !instantiate.isSet(field) && field.getDefaultValue() != null;
    }

    private static void checkThatMandatoryFieldsAreFilled(GlobType type, MutableGlob instantiate, String prefix) throws EnvironmentVariableNotSetException {
        for (Field field : type.getFields()) {
            if (!instantiate.isSet(field) && field.hasAnnotation(Mandatory.KEY)) {
                throw new EnvironmentVariableNotSetException("Required environment Variable is not set:" + convertToEnvVar(prefix, field));
            }
        }
    }

    private static String convertToEnvVar(String prefix, Field field) {
        String envVar = (prefix != null ? prefix.toUpperCase(Locale.ROOT) : "") + camelToSnake(field.getName()).toUpperCase(Locale.ROOT);
        envVar = envVar.replace(".", "_");
        return envVar;
    }

    private static String camelToSnake(String str) {

        // Empty String
        String result = "";

        // Append first character(in lower case)
        // to result string
        char c = str.charAt(0);
        result = result + Character.toLowerCase(c);

        // Traverse the string from
        // ist index to last index
        for (int i = 1; i < str.length(); i++) {

            char ch = str.charAt(i);

            // Check if the character is upper case
            // then append '_' and such character
            // (in lower case) to result string
            if (Character.isUpperCase(ch)) {
                result = result + '_';
                result
                        = result
                        + Character.toLowerCase(ch);
            }

            // If the character is lower case then
            // add such character into result string
            else {
                result = result + ch;
            }
        }

        // return the result
        return result;
    }
}
