package com.x10.auction_house.market.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemCategoryRepository extends JpaRepository<ItemCategoryEntity, ItemCategoryId> {
	@Query("""
			select distinct category.label
			from ItemCategoryEntity category
			where category.label is not null
			order by category.label
			""")
	List<String> findDistinctLabelsOrderByLabel();

	@Query("""
			select category.label
			from ItemCategoryEntity category
			where category.id.itemClass = :itemClass
			  and category.id.itemSubclass = :itemSubclass
			  and category.id.inventoryType = :inventoryType
			  and category.label is not null
			order by category.label
			""")
	List<String> findLabels(@Param("itemClass") short itemClass,
			@Param("itemSubclass") short itemSubclass,
			@Param("inventoryType") short inventoryType);
}
