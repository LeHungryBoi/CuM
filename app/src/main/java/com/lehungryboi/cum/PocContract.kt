package com.lehungryboi.cum

object PocContract {
    const val APP_PACKAGE = "com.lehungryboi.cum"
    const val SYSTEM_PACKAGE = "android"

    const val ACTION_SET_ENABLED = "$APP_PACKAGE.action.SET_ENABLED"
    const val ACTION_CONFIGURE_EDGES = "$APP_PACKAGE.action.CONFIGURE_EDGES"
    const val ACTION_SHOW_TEST_AREA = "$APP_PACKAGE.action.SHOW_TEST_AREA"
    const val ACTION_STATUS_REQUEST = "$APP_PACKAGE.action.STATUS_REQUEST"
    const val ACTION_STATUS_RESPONSE = "$APP_PACKAGE.action.STATUS_RESPONSE"

    const val EXTRA_ENABLED = "enabled"
    const val EXTRA_LEFT_EDGE_ENABLED = "left_edge_enabled"
    const val EXTRA_RIGHT_EDGE_ENABLED = "right_edge_enabled"
    const val EXTRA_HOOK_READY = "hook_ready"
    const val EXTRA_LAST_EVENT = "last_event"
    const val EXTRA_ERROR = "error"
}
