package io.github.vrooyenjs.diagram.sample;

import java.util.List;
import java.util.Map;

/**
 * A class with fields of each form.
 *
 * @param <T> a type variable, which is not a type of the diagram
 */
public class Drawing<T> extends BaseShape {

    /** A type argument inside another one, and a nested type. */
    protected Map<String, List<? extends Point.Axis>> axes;

    /** An array. */
    protected Colour[] colours;

    /** Types that a diagram does not show. */
    protected T any;

    /** A number. */
    protected int count;

    /** Its own type. */
    protected Drawing<?> parent;

    /** Its superclass, which shows as a parent and as a field. */
    protected BaseShape base;

    /** Makes a drawing. */
    public Drawing() {
        super();
    }
}
