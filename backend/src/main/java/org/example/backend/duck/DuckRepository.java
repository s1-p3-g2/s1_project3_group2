package org.example.backend.duck;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
* The jpa repository for accessing the ducks table.
*
*/
//For some reason despite having a preceding line it can't detect that there is one
//Additionally the line that
@SuppressWarnings("javadoc.RequireEmptyLineBeforeBlockTagGroupCheck")
@Repository
public interface DuckRepository extends JpaRepository<Duck, Integer> {
  /**
  * finds all the ducks and then sorts them by rank descending.
  * 
  * @return {@link List} of {@link Duck} 
  */
  List<Duck> findAllByOrderByRatingScoreDesc();
}