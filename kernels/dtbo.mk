#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

MKDTIMG := $(HOST_OUT_EXECUTABLES)/mkdtimg$(HOST_EXECUTABLE_SUFFIX)

MTK_DTBO_TREE := ../klee-modules/arch/$(KERNEL_ARCH)/boot/dts
MTK_DTBO_BUILD_OUT := $(DTBO_OUT)/build
MTK_DTBO_OUT_DIR := $(MTK_DTBO_BUILD_OUT)/$(MTK_DTBO_TREE)

$(DTBO_OUT):
	mkdir -p $(DTBO_OUT)

$(BOARD_PREBUILT_DTBOIMAGE): $(DTC) $(MKDTIMG) $(DTBO_OUT) $(ALL_KERNEL_DEFCONFIG_SRCS)
	@echo "Building MTK dtbo.img"
	$(hide) rm -rf $(MTK_DTBO_OUT_DIR)
	$(hide) mkdir -p $(MTK_DTBO_BUILD_OUT) $(dir $@)
	$(call make-kernel-config,$(MTK_DTBO_BUILD_OUT),$(ALL_KERNEL_DEFCONFIG_SRCS))
	$(call internal-make-kernel-target,$(MTK_DTBO_BUILD_OUT),dtstree=$(MTK_DTBO_TREE) mediatek/klee.dtb)
	@rm -f $@
	$(MKDTIMG) create $@ --page_size=2048 $(MTK_DTBO_OUT_DIR)/mediatek/klee.dtb
	$(hide) touch -c $(DTBO_OUT)
