package net.md_5.bungee.api.chat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configures how a type or field is represented by {@link ToStr}.
 *
 * <p>On a type, {@link #name()} sets its displayed name. On a field, options
 * control whether and how that field is included in the string.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.FIELD, ElementType.TYPE })
@interface ToStrOptions
{
    /**
     * Whether to omit this field from toString.
     *
     * @return {@code true} to omit the field
     */
    boolean omit() default false;

    /**
     * The field's position among fields of the same declaring type. Fields
     * using {@link Order#DEFINITION_ORDER} retain their declaration order.
     *
     * @return the field order
     */
    int order() default Order.DEFINITION_ORDER;

    /**
     * Whether to include the field when its value is {@code null}.
     *
     * @return {@code true} to include null values
     */
    boolean showIfNull() default false;

    /**
     * The displayed name for the type or field. An empty value uses the type's
     * simple name or the field's declared name.
     *
     * @return the displayed name, or an empty string for the default name
     */
    String name() default "";

    /**
     * Whether to append the field value's fields inline, without a field name
     * or enclosing type name.
     *
     * @return {@code true} to flatten the field value
     */
    boolean flatten() default false;

    /**
     * Special positions available for {@link #order()}.
     */
    interface Order
    {
        /** Sort before fields in definition order. */
        int FIRST = Integer.MIN_VALUE;

        /** Preserve the field's definition order. */
        int DEFINITION_ORDER = 0;

        /** Sort after fields in definition order. */
        int LAST = Integer.MAX_VALUE;
    }
}
