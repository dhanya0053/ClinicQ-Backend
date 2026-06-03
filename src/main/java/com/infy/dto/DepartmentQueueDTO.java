package com.infy.dto;

import java.util.List;

import lombok.Data;

@Data
public class DepartmentQueueDTO {
	
	private String departmentName;
	private List<DoctorQueueDTO> doctors;

}
