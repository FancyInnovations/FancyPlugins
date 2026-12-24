package com.fancyinnovations.fancydialogs.api.data;

import com.google.gson.annotations.SerializedName;

/**
 * What the client does with a dialog after the player clicked a button or a click event in the body
 */
public enum DialogAfterAction {

    /**
     * Closes the dialog. This is the default
     */
    @SerializedName("close") CLOSE,

    /**
     * Keeps the dialog open. Use the close_dialog action or Dialog#close to close it
     */
    @SerializedName("none") NONE,

    /**
     * Shows a waiting screen until the server opens another dialog or closes the current one
     */
    @SerializedName("wait_for_response") WAIT_FOR_RESPONSE

}
