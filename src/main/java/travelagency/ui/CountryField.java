package travelagency.ui;

import java.util.List;
import java.util.Optional;
import travelagency.model.Countries;

/** A text field that suggests country names. */
public final class CountryField extends SuggestField {

    @Override
    List<Suggestion> suggestions(String text) {
        return Countries.suggest(text, MAX_SUGGESTIONS).stream()
                .map(country -> new Suggestion(country, () -> choose(country)))
                .toList();
    }

    @Override
    Optional<String> tidy(String text) {
        return Countries.find(text);
    }
}
