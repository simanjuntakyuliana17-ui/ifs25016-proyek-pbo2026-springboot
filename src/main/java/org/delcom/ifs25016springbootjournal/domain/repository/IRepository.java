package org.delcom.ifs25016springbootjournal.domain.repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository generik yang dipakai ulang semua entity.
 *
 * @param <T>  tipe entity
 * @param <ID> tipe primary key
 */
public interface IRepository<T, ID> {

    Optional<T> findById(ID id);

    List<T> findAll();

    /** Insert bila id null, update bila sudah ada. Mengembalikan entity dengan id terisi. */
    T save(T entity);

    /** @return true bila ada baris yang dihapus */
    boolean deleteById(ID id);

    long count();
}
