package ci.architectjuniors.kobapay.userwallet.utils;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Pageables {
    private Pageables() {
    }

    public static Pageable sanitize(Pageable pageable, Set<String> allowed, Sort fallback) {
        List<Sort.Order> ok = pageable.getSort().stream()
                .filter(o -> allowed.contains(o.getProperty())).toList();
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                ok.isEmpty() ? fallback : Sort.by(ok));
    }
}