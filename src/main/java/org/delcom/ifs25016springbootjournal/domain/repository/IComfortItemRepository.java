package org.delcom.ifs25016springbootjournal.domain.repository;

import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;

import java.util.List;

public interface IComfortItemRepository extends IRepository<ComfortItem, Integer> {

    /** Semua item milik pengguna, terbaru dulu. */
    List<ComfortItem> findByUser(int userId);

    int deleteByUserId(int userId);
}
