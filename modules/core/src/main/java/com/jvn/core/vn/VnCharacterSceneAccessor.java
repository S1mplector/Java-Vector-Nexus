package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.jvn.core.animation.SceneAccessor;
import com.jvn.core.animation.TimelineDrivenEntity;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Sprite2D;

/**
 * Lets timelines move the characters of a story, which are not entities of a scene.
 *
 * <p>A timeline looks up what it moves by name. This class answers each name with an entity that isn't drawn
 * itself, a proxy. The timeline writes its values into the proxy, and the story's renderer reads them and
 * applies them on top of the character's usual place. Names can stand for a whole character, a layer or a layer
 * group, see {@link LayerTargetNaming}.
 *
 * <p>Proxies are made when a timeline first asks for them, also for names that nothing in the story uses, and
 * stay until {@link #clear}. Lookups are safe from several threads, but the list of event cues isn't.
 */
public class VnCharacterSceneAccessor implements SceneAccessor {
    private final Map<String, TimelineProxyEntity> proxies = new ConcurrentHashMap<>();
    private final List<EventRecord> eventLog = new ArrayList<>();
    private volatile boolean layerDepths;
    private String lastExpressionTarget = "";
    private String lastExpressionValue = "";

    /**
     * An event cue that a timeline has reached.
     *
     * @param type kind of the cue, such as {@code expression}
     * @param payload the cue's values by name
     */
    public record EventRecord(String type, Map<String, String> payload) {}

    /**
     * Returns the proxy for a name and creates it if there is none yet. Unlike in a real scene, every name that
     * isn't blank is found.
     */
    @Override
    public Entity2D findEntity(String name) {
        if (name == null || name.isBlank()) return null;
        return proxies.computeIfAbsent(name, k -> new TimelineProxyEntity(this));
    }

    /**
     * Notes an event cue in the log. For an {@code expression} cue, its target and value are also kept, see
     * {@link #getLastExpressionTarget}. The cue has no other effect here.
     */
    @Override
    public void onEventCue(String type, Map<String, String> payload) {
        eventLog.add(new EventRecord(type, payload));
        if ("expression".equals(type)) {
            lastExpressionTarget = payload.getOrDefault("target", "");
            lastExpressionValue = payload.getOrDefault("value", "");
        }
    }

    /**
     * Returns the proxy for a name without creating one. Renderers use this so that asking doesn't make
     * characters count as moved.
     *
     * @param characterName name of a character, layer or group; must not be {@code null}
     * @return the proxy, or {@code null} if no timeline has asked for this name
     */
    public Entity2D getProxy(String characterName) {
        return proxies.get(characterName);
    }

    /** Returns whether a timeline has asked for any entity since the last {@link #clear}. */
    public boolean hasProxies() {
        return !proxies.isEmpty();
    }

    /**
     * Returns whether a timeline has moved any layer or group to another depth since the last {@link #clear}.
     * The renderer only needs to sort layers if this is the case.
     */
    public boolean hasLayerDepths() {
        return layerDepths;
    }

    /**
     * Returns all event cues since the last {@link #clear}, oldest first. The list is an unmodifiable view that
     * keeps growing.
     */
    public List<EventRecord> getEventLog() {
        return Collections.unmodifiableList(eventLog);
    }

    /** Returns the character of the last {@code expression} cue; empty if there was none or it named none. */
    public String getLastExpressionTarget() { return lastExpressionTarget; }
    /** Returns the expression of the last {@code expression} cue; empty if there was none or it named none. */
    public String getLastExpressionValue() { return lastExpressionValue; }

    /**
     * Removes all proxies, event cues and what is known about depths. Call this when another story is loaded,
     * or its characters start with what timelines did in the previous one.
     */
    public void clear() {
        proxies.clear();
        layerDepths = false;
        eventLog.clear();
        lastExpressionTarget = "";
        lastExpressionValue = "";
    }

    /**
     * Entity that takes a timeline's values for a character, layer or group.
     *
     * <p>It remembers which values were set on purpose. The renderer needs this because a position of 0 set by
     * a timeline is something different from no position at all: only the axes that a timeline drives are
     * applied, and on the others the character stays at its usual place.
     *
     * <p>Without a center of rotation from a timeline, it turns and scales around the middle of the lower edge,
     * where the character stands.
     */
    public static final class TimelineProxyEntity extends Sprite2D implements TimelineDrivenEntity {
        private final VnCharacterSceneAccessor owner;
        /** Layer order of the character when a timeline last set the depth, or NaN if none did. */
        private double usualDepth = Double.NaN;
        private boolean timelineZ;
        private boolean timelineX;
        private boolean timelineY;
        private boolean timelineOriginX;
        private boolean timelineOriginY;

        /**
         * Creates a proxy that no timeline has moved yet.
         *
         * @param owner accessor that is told when the depth changes
         */
        private TimelineProxyEntity(VnCharacterSceneAccessor owner) {
            super("", 0, 0);
            this.owner = owner;
            // VN character timelines are applied as offsets from the slot top-left.
            // Without an authored pivot, mirror/scale should still use the normal
            // character footing rather than the sprite's top-left corner.
            this.originX = 0.5;
            this.originY = 1.0;
        }

        /**
         * Sets the position on the axes that the timeline drives, and marks only these as driven. The value of
         * the other axis is ignored.
         */
        @Override
        public void setTimelinePosition(double x, double y, boolean hasX, boolean hasY) {
            if (hasX) {
                this.x = x;
                timelineX = true;
            }
            if (hasY) {
                this.y = y;
                timelineY = true;
            }
        }

        /** Sets both axes and marks both as driven by a timeline. */
        @Override
        public void setPosition(double x, double y) {
            super.setPosition(x, y);
            timelineX = true;
            timelineY = true;
        }

        /** Sets the center of rotation as fractions of the size, and marks both axes as set by a timeline. */
        @Override
        public void setOrigin(double ox, double oy) {
            super.setOrigin(ox, oy);
            timelineOriginX = true;
            timelineOriginY = true;
        }

        /** Sets the depth and marks it as set by a timeline. A value that isn't finite counts as 0. */
        @Override
        public void setZ(double z) {
            super.setZ(Double.isFinite(z) ? z : 0.0);
            timelineZ = true;
            if (getDepthOffset() != 0.0) owner.layerDepths = true;
        }

        /**
         * Tells the proxy which layer order the character has while a timeline moves this layer in depth. The
         * timeline's depth only makes sense next to it, see {@link #getDepthOffset}.
         *
         * @param usualDepth the character's layer order
         */
        void setUsualDepth(double usualDepth) {
            this.usualDepth = usualDepth;
            if (getDepthOffset() != 0.0) owner.layerDepths = true;
        }

        /**
         * Returns how far in front of its character a layer is drawn. The distance stays when the character
         * gets another layer order.
         *
         * @return the distance; negative behind the character, and 0 if no timeline set the depth or the
         *     character's own order isn't known
         */
        public double getDepthOffset() {
            return !timelineZ || Double.isNaN(usualDepth) ? 0.0 : getZ() - usualDepth;
        }

        @Override
        public boolean hasTimelineX() {
            return timelineX;
        }

        @Override
        public boolean hasTimelineY() {
            return timelineY;
        }

        /**
         * Returns whether a timeline set the horizontal center of rotation. Otherwise the renderer may use the
         * one of the layer group.
         */
        public boolean hasTimelineOriginX() {
            return timelineOriginX;
        }

        /** Returns whether a timeline set the vertical center of rotation. */
        public boolean hasTimelineOriginY() {
            return timelineOriginY;
        }
    }
}
