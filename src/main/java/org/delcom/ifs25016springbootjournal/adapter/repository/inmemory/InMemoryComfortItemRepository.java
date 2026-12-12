package org.delcom.ifs25016springbootjournal.adapter.repository.inmemory;

import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.repository.IComfortItemRepository;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class InMemoryComfortItemRepository extends InMemoryRepository<ComfortItem> implements IComfortItemRepository {

    public InMemoryComfortItemRepository() {
        super(ComfortItem::getId, ComfortItem::setId);
    }

    @Override
    protected ComfortItem copy(ComfortItem s) {
        ComfortItem c = new ComfortItem();
        c.setId(s.getId());
        c.setUserId(s.getUserId());
        c.setKind(s.getKind());
        c.setTitle(s.getTitle());
        c.setContent(s.getContent());
        c.setForMood(s.getForMood());
        c.setCreatedAt(s.getCreatedAt());
        return c;
    }

    @Override
    public List<ComfortItem> findByUser(int userId) {
        return snapshot().stream()
                .filter(c -> c.getUserId() == userId)
                .sorted(Comparator.comparing(ComfortItem::getCreatedAt).thenComparing(ComfortItem::getId).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public int deleteByUserId(int userId) {
        List<Integer> ids = snapshot().stream().filter(c -> c.getUserId() == userId).map(ComfortItem::getId).toList();
        ids.forEach(this::deleteById);
        return ids.size();
    }
}
