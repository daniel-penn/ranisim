/* Ranisim Linux gesture bridge. Uses a separate XCB connection so no events
 * are removed from AWT's queue. Only subscribe on the editor window. */
#include <jawt.h>
#include <jawt_md.h>
#include <poll.h>
#include <stdlib.h>
#include <xcb/xinput.h>

#define JNI(name) Java_com_cburch_logisim_gui_generic_LinuxGestures_##name

JNIEXPORT jlong JNICALL JNI(windowId)(JNIEnv *env, jclass cls, jobject window) {
    JAWT awt = { .version = JAWT_VERSION_1_4 };
    if (!JAWT_GetAWT(env, &awt)) return 0;
    JAWT_DrawingSurface *surface = awt.GetDrawingSurface(env, window);
    if (!surface) return 0;
    jlong id = 0;
    if (!(surface->Lock(surface) & JAWT_LOCK_ERROR)) {
        JAWT_DrawingSurfaceInfo *info = surface->GetDrawingSurfaceInfo(surface);
        if (info) {
            JAWT_X11DrawingSurfaceInfo *x = info->platformInfo;
            id = x->drawable;
            surface->FreeDrawingSurfaceInfo(info);
        }
        surface->Unlock(surface);
    }
    awt.FreeDrawingSurface(surface);
    return id;
}

typedef struct {
    xcb_connection_t *connection;
    xcb_window_t window;
    uint8_t opcode;
} Listener;

JNIEXPORT jlong JNICALL JNI(open)(JNIEnv *env, jclass cls, jlong window) {
    xcb_connection_t *c = xcb_connect(NULL, NULL);
    const xcb_query_extension_reply_t *ext = xcb_get_extension_data(c, &xcb_input_id);
    if (!ext || !ext->present) goto failure;
    xcb_input_xi_query_version_reply_t *v = xcb_input_xi_query_version_reply(c,
            xcb_input_xi_query_version(c, 2, 4), NULL);
    if (!v) goto failure;
    int minor = v->major_version == 2 ? v->minor_version : 0;
    free(v);
    if (minor < 2) goto failure;

    int active = 0;
    if (minor >= 4) {
        struct { xcb_input_event_mask_t header; uint32_t bits; } pinch = {
            { XCB_INPUT_DEVICE_ALL_MASTER, 1 },
            (1u << XCB_INPUT_GESTURE_PINCH_BEGIN) | (1u << XCB_INPUT_GESTURE_PINCH_UPDATE)
                    | (1u << XCB_INPUT_GESTURE_PINCH_END)
        };
        xcb_generic_error_t *error = xcb_request_check(c,
                xcb_input_xi_select_events_checked(c, window, 1, &pinch.header));
        active = !error;
        free(error);
    }

    // A passive touch grab lets us hand a one-finger tap/drag back to AWT.
    uint32_t touch = XCB_INPUT_XI_EVENT_MASK_TOUCH_BEGIN | XCB_INPUT_XI_EVENT_MASK_TOUCH_UPDATE
            | XCB_INPUT_XI_EVENT_MASK_TOUCH_END;
    uint32_t any = XCB_INPUT_MODIFIER_MASK_ANY;
    xcb_input_xi_passive_grab_device_reply_t *grab = xcb_input_xi_passive_grab_device_reply(c,
            xcb_input_xi_passive_grab_device(c, XCB_CURRENT_TIME, window, XCB_NONE, 0,
                    XCB_INPUT_DEVICE_ALL_MASTER, 1, 1, XCB_INPUT_GRAB_TYPE_TOUCH_BEGIN,
                    XCB_INPUT_GRAB_MODE_22_TOUCH, XCB_GRAB_MODE_ASYNC, 0, &touch, &any), NULL);
    if (grab && !grab->num_modifiers) active = 1;
    free(grab);
    if (!active) goto failure;
    Listener *l = malloc(sizeof(*l));
    if (!l) goto failure;
    *l = (Listener) { c, window, ext->major_opcode };
    return (jlong)(intptr_t)l;
failure:
    xcb_disconnect(c);
    return 0;
}

// Return the XI event number, zero on timeout, or -1 when disconnected.
JNIEXPORT jint JNICALL JNI(next)(JNIEnv *env, jclass cls, jlong handle, jdoubleArray data) {
    Listener *l = (Listener *)(intptr_t)handle;
    xcb_connection_t *c = l->connection;
    xcb_generic_event_t *raw = xcb_poll_for_event(c);
    if (!raw) {
        if (xcb_connection_has_error(c)) return -1;
        struct pollfd fd = { xcb_get_file_descriptor(c), POLLIN, 0 };
        if (poll(&fd, 1, 500) <= 0) return 0;
        raw = xcb_poll_for_event(c);
        if (!raw) return 0;
    }
    int type = 0;
    xcb_ge_generic_event_t *ge = (xcb_ge_generic_event_t *)raw;
    if (ge->response_type == XCB_GE_GENERIC && ge->extension == l->opcode) {
        type = ge->event_type;
        if (type >= XCB_INPUT_GESTURE_PINCH_BEGIN && type <= XCB_INPUT_GESTURE_PINCH_END) {
            xcb_input_gesture_pinch_begin_event_t *p = (void *)raw;
            jdouble values[] = {p->root_x / 65536., p->root_y / 65536., p->scale / 65536., 0};
            (*env)->SetDoubleArrayRegion(env, data, 0, 4, values);
        } else if (type >= XCB_INPUT_TOUCH_BEGIN && type <= XCB_INPUT_TOUCH_END) {
            xcb_input_touch_begin_event_t *t = (void *)raw;
            jdouble values[] = {t->root_x / 65536., t->root_y / 65536., t->detail, t->deviceid};
            (*env)->SetDoubleArrayRegion(env, data, 0, 4, values);
        } else type = 0;
    }
    free(raw);
    return type;
}

JNIEXPORT void JNICALL JNI(decide)(JNIEnv *env, jclass cls, jlong handle, jint device, jlong id, jboolean accept) {
    Listener *l = (Listener *)(intptr_t)handle;
    xcb_input_xi_allow_events(l->connection, XCB_CURRENT_TIME, device,
            accept ? XCB_INPUT_EVENT_MODE_ACCEPT_TOUCH : XCB_INPUT_EVENT_MODE_REJECT_TOUCH,
            id, l->window);
    xcb_flush(l->connection);
}

JNIEXPORT void JNICALL JNI(close)(JNIEnv *env, jclass cls, jlong handle) {
    Listener *l = (Listener *)(intptr_t)handle;
    xcb_disconnect(l->connection);
    free(l);
}
