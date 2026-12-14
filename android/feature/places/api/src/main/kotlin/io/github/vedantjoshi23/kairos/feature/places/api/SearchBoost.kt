package io.github.vedantjoshi23.kairos.feature.places.api

/**
 * The commute mode as BC6 sees it (DOM-PLACES v1.1.0 §2; ADR-0014): a category that re-orders
 * search results and never removes them. `app/` maps the trip's mode onto it; [NONE] is used
 * before a mode is chosen.
 */
enum class SearchBoost { RAIL, ROAD, CYCLE, WALK, NONE }
