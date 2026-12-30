package com.fancyinnovations.fancyholograms.storage.json.model;

import com.google.gson.JsonElement;

import java.util.List;
import java.util.Map;

/**
 * @param description  a short summary of the template
 * @param instructions what has to be configured after creating a hologram from the template
 * @param trait_data   the configuration of the attached traits, by trait name
 */
public record JsonTemplateData(
        String description,
        List<String> instructions,
        Map<String, JsonElement> trait_data
) {
}
