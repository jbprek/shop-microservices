package com.example.shop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;

class CategoryTest {

	Category hardware = Category.root("  Hardware ");
	Category peripherals = Category.childOf(hardware, "Peripherals");
	Category inputDevices = Category.childOf(peripherals, "Input devices");
	Category mouse = Category.childOf(inputDevices, "Mouse");
	Category keyboard = Category.childOf(inputDevices, "Keyboard");
	Category monitors = Category.childOf(peripherals, "Monitors");
	Category software = Category.root("Software");

	CategoryHierarchy hierarchy = new CategoryHierarchy(
			List.of(mouse, software, hardware, keyboard, inputDevices, monitors, peripherals));

	@Test
	void buildsTreeOfAnyDepth() {

		assertThat(hardware.getName()).isEqualTo("Hardware");
		assertThat(hardware.isRoot()).isTrue();
		assertThat(mouse.isRoot()).isFalse();
		assertThat(mouse.getParentId()).isEqualTo(inputDevices.getId());
	}

	@Test
	void resolvesPathFromRoot() {

		assertThat(hierarchy.pathTo(mouse.getId())).extracting(Category::getName)
				.containsExactly("Hardware", "Peripherals", "Input devices", "Mouse");
		assertThat(hierarchy.pathTo(software.getId())).containsExactly(software);
		assertThat(hierarchy.pathTo(null)).isEmpty();
		assertThat(hierarchy.pathTo(CategoryId.newId())).isEmpty();
	}

	@Test
	void knowsLeaves() {

		assertThat(hierarchy.isLeaf(mouse.getId())).isTrue();
		assertThat(hierarchy.isLeaf(software.getId())).isTrue();
		assertThat(hierarchy.isLeaf(inputDevices.getId())).isFalse();
		assertThat(hierarchy.isLeaf(hardware.getId())).isFalse();
	}

	@Test
	void resolvesSubtreeAtAnyDepth() {

		assertThat(hierarchy.subtreeOf(peripherals.getId())).containsExactlyInAnyOrder(peripherals.getId(),
				inputDevices.getId(), mouse.getId(), keyboard.getId(), monitors.getId());
		assertThat(hierarchy.subtreeOf(mouse.getId())).containsExactly(mouse.getId());
	}

	@Test
	void rejectsInvalidNamesAndSelfParent() {

		assertThatIllegalArgumentException().isThrownBy(() -> Category.root(" "));
		assertThatIllegalArgumentException().isThrownBy(() -> Category.root("x".repeat(101)));

		var id = CategoryId.newId();
		assertThatIllegalArgumentException().isThrownBy(() -> new Category(id, "Loop", id));
	}
}
