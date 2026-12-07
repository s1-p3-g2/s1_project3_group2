package org.example.backend.comments.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "comments")
public class CommentEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "comment_id")
  private Integer id;

  @Column(name = "user_id", nullable = false)
  private Integer userId;

  @Column(name = "duck_id", nullable = false)
  private Integer duckId;

  @Column(name = "comment_text", nullable = false, length = 500)
  private String comment;

  protected CommentEntity() {
  }

  public CommentEntity(Integer userId, Integer duckId, String comment) {
    this.userId = userId;
    this.duckId = duckId;
    this.comment = comment;
  }

  public Integer getId() {
    return id;
  }

  public void setId(Integer id) {
    this.id = id;
  }

  public Integer getUserId() {
    return userId;
  }

  public Integer getDuckId() {
    return duckId;
  }

  public void setUserId(Integer userId) {
    this.userId = userId;
  }

  /*
   SPOTBUGS WARNING: NM_METHOD_NAMING_CONVENTION
     https://docs.pmd-code.org/pmd-doc-7.24.0/pmd_rules_java_errorprone.html#avoidfieldnamematchingmethodname
     Doesn't like CommentEntity.Id() method, changed method to not start with a capital letter
  */
  /*
   PMD WARNING: AvoidFieldNameMatchingMethodName ️
     https://docs.pmd-code.org/pmd-doc-7.24.0/pmd_rules_java_errorprone.html#avoidfieldnamematchingmethodname
     Doesn't like CommentEntity.Id() method
   spotbugs WARNING: NM_METHOD_NAMING_CONVENTION
     doesnt like method Id()
  */
//12/7/26 - victoria removed the method public Interger Id because it a) gets rid of the pmd errors mentioned
//          b) it also is redundant since you already have a getID method.. so it just doesnt rly make sense
//          c) you don't have a field for the text body of the comment. why????
  public void setDuckId(Integer duckId) {
    this.duckId = duckId;
  }

  public String getComment() {
    return comment;
  }

  public void setComment(String comment) {
    this.comment = comment;
  }
}
